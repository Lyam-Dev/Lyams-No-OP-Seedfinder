package seedfinder.legacy;
import seedfinder.math.SeedMath;


import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import seedfinder.shared.MixedSearch;
import seedfinder.shared.RouteAdvice;
import seedfinder.shared.SupplementalEvidence;
import java.util.stream.LongStream;

/** Automatic guide: bounded loaded-section scans on client thread, recovery off-thread. */
final class LegacyAuto {
 final LegacyGame game;final LegacyPatterns patterns;
 LegacyEngine.Evidence evidence;
 final Set<Long> scanned=new HashSet<>(),biomeCells=new HashSet<>();
 final Map<Long,Object[]> cache=new HashMap<>();
 final Set<String> dungeonSeen=new HashSet<>();final Queue<LegacyDungeon> pendingDungeons=new ArrayDeque<>();
 volatile Set<Long> dungeonLower=Collections.emptySet();volatile boolean dungeonCorroborated;
 final Set<Integer> fungusRoots=new HashSet<>();LegacyFungus bestFungus;
 final Map<String,int[]> marks=new LinkedHashMap<>();
 final List<int[]> offsets=new ArrayList<>();
 final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"seedfinder-legacy-recovery");t.setDaemon(true);return t;});
 final Queue<String> messages=new ConcurrentLinkedQueue<>();
 final AtomicBoolean running=new AtomicBoolean(),dungeonRunning=new AtomicBoolean();
 final ExecutorService dungeonWorker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"seedfinder-dungeon");t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);return t;});
 AtomicBoolean stop=new AtomicBoolean();
 volatile Set<Long> lower=Collections.emptySet(),worlds=Collections.emptySet();
 volatile String state="";
 volatile int generation=0;
 Object lastWorld,lastConnection;int lastDimension=Integer.MIN_VALUE;boolean active;
 final int[] endHeights=new int[10];
 int centerX=Integer.MIN_VALUE,centerZ,cursor,ticks,scanX,scanZ,sectionY=-1,attemptCount=-1,validateCount=-1;
 Long validateHash;int validateBiomes=-1;
 LegacyAuto(String version)throws Exception{
  game=new LegacyGame(version);patterns=new LegacyPatterns(game.v);evidence=new LegacyEngine.Evidence(game.v);
  for(int r=0;r<=12;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(Math.max(Math.abs(x),Math.abs(z))==r)offsets.add(new int[]{x,z});
 }
 void cancel(){active=false;stop.set(true);generation++;state="Stopped";}
 void reset(){
  cancel();Arrays.fill(endHeights,0);evidence=new LegacyEngine.Evidence(game.v);scanned.clear();biomeCells.clear();cache.clear();marks.clear();dungeonSeen.clear();pendingDungeons.clear();fungusRoots.clear();bestFungus=null;dungeonLower=Collections.emptySet();dungeonCorroborated=false;cursor=0;sectionY=-1;centerX=Integer.MIN_VALUE;attemptCount=-1;validateCount=-1;validateBiomes=-1;validateHash=null;lower=Collections.emptySet();worlds=Collections.emptySet();messages.clear();
 }
 void start(){reset();stop=new AtomicBoolean();active=true;state="Scanning";say("Seedfinder started. Explore new terrain; structures and biomes are collected automatically.");}
 void say(String s){messages.add(s);}
 void tick(Object mc)throws Exception{
  game.bind(mc);
  Object connected=game.connection();
  if(lastConnection!=connected){
   if(lastConnection!=null){reset();say("Server changed. Use /seedfinder start again.");}
   lastConnection=connected;lastWorld=null;lastDimension=Integer.MIN_VALUE;
  }
  if(game.world==null||game.player==null)return;
  int dimension=game.dimension();
  if(game.world!=lastWorld){
   if(lastWorld!=null&&dimension==lastDimension){reset();say("World changed. Use /seedfinder start again.");}
   // Same connection, new dimension: preserve evidence, not chunk cache.
   scanned.clear();cache.clear();marks.clear();centerX=Integer.MIN_VALUE;cursor=0;sectionY=-1;
   lastWorld=game.world;lastDimension=dimension;
  }
  String s;while((s=messages.poll())!=null)game.tell(s,false);
  if(!active)return;
  if(!game.overworld()&&dimension!=1){
   if(dimension==-1&&game.v.isNewerOrEqualTo(ReleaseVersion.v1_16)){
    Long netherHash=game.hash();if(netherHash!=null)evidence.hash=netherHash;
    scanNether();
    if(++ticks%10==0){
     maybeSolve();
     if(worlds.size()==1){game.tell("Seed found: "+worlds.iterator().next(),false);active=false;return;}
     game.tell(dungeonRunning.get()?"Checking warped fungus":"Explore warped forests | Or return to Overworld",true);
    }
    return;
   }
   if(++ticks%10==0){
    if(lastDimension==1&&game.v.isNewerOrEqualTo(ReleaseVersion.v1_9)&&evidence.pillars==null&&!running.get()){
     scanEndPillars();int n=0;for(int h:endHeights)if(h!=0)n++;
     game.tell("End pillars: "+n+"/10 | Return when ready",true);
    }else game.tell("Return to the Overworld to continue",true);
   }
   return;
  }
  if(dimension==1&&game.v.isNewerOrEqualTo(ReleaseVersion.v1_9)&&evidence.pillars==null&&ticks%10==0&&!running.get())scanEndPillars();
  Long h=game.hash();if(h!=null)evidence.hash=h;
  int px=(int)Math.floor(game.x())>>4,pz=(int)Math.floor(game.z())>>4;
  if(centerX==Integer.MIN_VALUE||Math.abs(px-centerX)>2||Math.abs(pz-centerZ)>2){centerX=px;centerZ=pz;cursor=0;sectionY=-1;cache.clear();}
  long deadline=System.nanoTime()+3_500_000L;
  // Work within a small frame budget; each section is also a discrete resumable unit.
  for(int work=0;work<6&&System.nanoTime()<deadline;work++){
   if(sectionY<0){
    int[] o=offsets.get(cursor++%offsets.size());scanX=centerX+o[0];scanZ=centerZ+o[1];
    if(scanned.contains(key(scanX,scanZ)))continue;
    Object[] ss=getSections(scanX,scanZ);if(ss==null)continue;
    boolean ready=true;for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(getSections(scanX+dx,scanZ+dz)==null)ready=false;
    if(!ready)continue;
    sectionY=0;if(dimension==0)sample(scanX,scanZ);
   }
   Object[] ss=getSections(scanX,scanZ);
   if(ss==null){sectionY=-1;continue;}
   if(sectionY>=ss.length){scanned.add(key(scanX,scanZ));sectionY=-1;continue;}
   if(game.nonempty(ss[sectionY])){
    patterns.scanSection(scanX,scanZ,sectionY,this::block,(t,x,z,y)->{if((dimension==1)==t.equals("end_city"))observe(t,x,z,y);});
    if(dimension==0&&sectionY<=6&&lower.isEmpty()&&pendingDungeons.size()<4)scanDungeon(ss[sectionY],scanX,scanZ,sectionY);
   }
   sectionY++;
  }
  if(++ticks%10!=0)return;
  maybeSolve();
  if(worlds.size()==1){
   long seed=worlds.iterator().next();game.tell("Candidate world seed: "+seed+" (verify independently)",false);game.tell("Seed found! See chat",true);active=false;return;
  }
  int[] nearest=null;double dist=Double.POSITIVE_INFINITY;
  for(int[] mark:marks.values()){double d=Math.hypot(mark[0]*16+8-game.x(),mark[1]*16+8-game.z());if(d<dist){nearest=mark;dist=d;}}
  if(nearest!=null&&dist<128)game.mark(nearest[0]*16,nearest[2],nearest[1]*16);
  String step=running.get()?state:dungeonRunning.get()?"Checking dungeon":lower.isEmpty()?"Explore new chunks":worlds.isEmpty()?"More evidence needed":worlds.size()+" candidates";
  game.tell("Found "+evidence.structures.size()+" | Biomes "+evidence.biomes.size()+" | "+step,true);
 }
 void scanEndPillars()throws Exception{
  boolean round=game.v.isOlderThan(ReleaseVersion.v1_14);
  for(int i=0;i<10;i++){
   if(endHeights[i]!=0)continue;
   int[] xz=SupplementalEvidence.center(i,round);
   if(getSections(xz[0]>>4,xz[1]>>4)==null)continue;
   for(int h=76;h<=103;h+=3){
    if("bedrock".equals(block(xz[0],h,xz[1]))&&"obsidian".equals(block(xz[0],h-1,xz[1]))){endHeights[i]=h;break;}
   }
  }
  for(int h:endHeights)if(h==0)return;
  Set<Long> ps=new HashSet<>(SeedMath.fromPillarHeights(endHeights));
  if(ps.isEmpty()){Arrays.fill(endHeights,0);say("End pillars do not match vanilla heights.");return;}
  evidence.pillars=endHeights.clone();evidence.pillarSeeds=Collections.unmodifiableSet(ps);
  lower=Collections.emptySet();worlds=Collections.emptySet();attemptCount=-1;validateCount=-1;
  say("All 10 End pillars recorded. Return to the Overworld to combine with structures.");
 }
 static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
 Object[] getSections(int x,int z)throws Exception{
  long k=key(x,z);Object[] ss=cache.get(k);if(ss!=null)return ss;
  Object chunk=game.chunk(x,z);if(chunk==null)return null;
  ss=game.sections(chunk);if(cache.size()>180)cache.clear();cache.put(k,ss);return ss;
 }
 String block(int x,int y,int z)throws Exception{
  if(y<0||y>255)return null;Object[] ss=getSections(x>>4,z>>4);
  if(ss==null||(y>>4)>=ss.length)return null;
  return game.section(ss[y>>4],x&15,y&15,z&15);
 }
 void scanNether()throws Exception{
  if(dungeonRunning.get()||!lower.isEmpty())return;
  int px=(int)Math.floor(game.x())>>4,pz=(int)Math.floor(game.z())>>4;
  if(centerX==Integer.MIN_VALUE||Math.abs(px-centerX)>2||Math.abs(pz-centerZ)>2){centerX=px;centerZ=pz;cursor=0;sectionY=-1;cache.clear();}
  if(sectionY<0){
   int[] o=offsets.get(cursor++%offsets.size());scanX=centerX+o[0];scanZ=centerZ+o[1];
   if(scanned.contains(key(scanX,scanZ)))return;
   boolean ready=true;for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(getSections(scanX+dx,scanZ+dz)==null)ready=false;
   if(!ready)return;sectionY=0;fungusRoots.clear();bestFungus=null;
  }
  Object[] ss=getSections(scanX,scanZ);if(ss==null){sectionY=-1;return;}
  if(sectionY>=Math.min(8,ss.length)){
   scanned.add(key(scanX,scanZ));sectionY=-1;
   if(bestFungus!=null&&fungusRoots.size()>=3)launchFungus(bestFungus,new HashSet<>(fungusRoots));
   return;
  }
  Object sec=ss[sectionY];int by=16*sectionY++;
  if(!game.nonempty(sec)||!game.mayContainWarpedStem(sec))return;
  for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
   if(!"warped_stem".equals(game.section(sec,x,y,z)))continue;
   int bx=scanX*16+x,bz=scanZ*16+z;
   if(!LegacyFungus.root(bx,by+y,bz,this::block))continue;
   fungusRoots.add(x*16+z);
   LegacyFungus candidate=LegacyFungus.inspect(bx,by+y,bz,this::block);
   if(candidate!=null&&(bestFungus==null||candidate.geometry.latticeInformation()>bestFungus.geometry.latticeInformation()))bestFungus=candidate;
  }
 }
 void launchFungus(LegacyFungus fungus,Set<Integer> roots){
  final int epoch=generation;final AtomicBoolean cancel=stop;dungeonRunning.set(true);
  say("Intact warped fungus found. Checking its natural generation.");
  dungeonWorker.submit(()->{
   try{
    Set<Long> c=fungus.recover(roots,cancel);
    if(epoch==generation&&!cancel.get()&&!c.isEmpty()){
     if(dungeonLower.isEmpty())dungeonLower=c;
     else{Set<Long> common=new HashSet<>(dungeonLower);common.retainAll(c);if(!common.isEmpty()){dungeonLower=common;dungeonCorroborated=true;}}
     say("Warped fungus yielded "+c.size()+" candidate structure seeds.");
    }
   }catch(Throwable ex){if(epoch==generation)say("Fungus search skipped: "+ex.getClass().getSimpleName());}
   finally{dungeonRunning.set(false);}
  });
 }
 void scanDungeon(Object sec,int cx,int cz,int sy)throws Exception{
  if(!game.mayContainSpawner(sec))return;
  for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
   if(!game.section(sec,x,y,z).equals("spawner"))continue;
   int bx=cx*16+x,by=sy*16+y,bz=cz*16+z;String k=bx+":"+by+":"+bz;
   if(dungeonSeen.contains(k))continue;
   String biome;try{biome=game.biome(bx,bz);}catch(Exception e){continue;}
   LegacyDungeon dungeon=LegacyDungeon.inspect(bx,by,bz,this::block,biome);
   if(dungeon!=null){dungeonSeen.add(k);pendingDungeons.add(dungeon);say("Intact dungeon found at "+bx+", "+by+", "+bz);}
  }
 }
 void observe(String type,int x,int z,int y){
  String id=type+":"+x+":"+z;if(marks.containsKey(id))return;
  try{
   // Treasure and monuments have permissive block materials: require the expected biome.
   if(type.equals("monument")||type.equals("buried_treasure")){
    String b=game.biome(x*16+8,z*16+8);
    if(b==null||!(type.equals("monument")?b.contains("ocean"):b.contains("beach")))return;
   }
   evidence.structure(type,x,z);marks.put(id,new int[]{x,z,y});say("Found "+type.replace('_',' ')+" at "+(x*16+8)+", "+(z*16+8));
  }catch(Exception ignored){}
 }
 void sample(int cx,int cz){
  if(evidence.biomes.size()>=80)return;
  long cell=key(cx>>3,cz>>3);if(biomeCells.contains(cell))return;
  try{
   int x=(cx<<4)+8,z=(cz<<4)+8;String b=game.biome(x,z);if(b==null||b.isEmpty())return;
   // Avoid biome borders and uncertain coarse biome samples. Each separate region contributes one sample.
   if(!b.equals(game.biome(x-4,z))||!b.equals(game.biome(x+4,z))||!b.equals(game.biome(x,z-4))||!b.equals(game.biome(x,z+4)))return;
   evidence.biomes.add(new LegacyEngine.Sample(b,x,z));biomeCells.add(cell);
  }catch(Exception ignored){}
 }
 LegacyEngine.Evidence snapshot(){
  LegacyEngine.Evidence e=new LegacyEngine.Evidence(game.v);e.structures.addAll(evidence.structures);e.biomes.addAll(evidence.biomes);e.hash=evidence.hash;e.slimes.addAll(evidence.slimes);e.pillars=evidence.pillars==null?null:evidence.pillars.clone();e.pillarSeeds=evidence.pillarSeeds;return e;
 }
 double bits(){double b=0;for(LegacyPlacement.Observation d:evidence.structures){MixedSearch.Rule r=d.rule;if(r!=null)b+=r.info();}return b;}
 void maybeSolve(){
  if(running.get())return;
  int n=evidence.structures.size(),bio=evidence.biomes.size();
  Long hash=evidence.hash;
  if(lower.isEmpty()){
   if(!dungeonLower.isEmpty()&&(hash!=null||dungeonCorroborated||n>=4)){
    Set<Long> candidates=new HashSet<>(dungeonLower);
    candidates.removeIf(seed->!LegacyEngine.matches(seed,evidence.structures)||!LegacyEngine.matchesSlimes(seed,evidence));
    if(candidates.size()>0&&candidates.size()<=256){
     lower=candidates;validateCount=n;validateBiomes=bio;validateHash=hash;launch(snapshot(),false);return;
    }
   }
   if(!pendingDungeons.isEmpty()&&!dungeonRunning.get())launchDungeon(pendingDungeons.remove());
   if(n==attemptCount||bits()<48||n<5)return;
   attemptCount=n;launch(snapshot(),true);return;
  }
  if(n!=validateCount||bio!=validateBiomes||!Objects.equals(hash,validateHash)){validateCount=n;validateBiomes=bio;validateHash=hash;launch(snapshot(),false);}
 }
 void launchDungeon(LegacyDungeon dungeon){
  final int epoch=generation;final AtomicBoolean cancel=stop;dungeonRunning.set(true);
  dungeonWorker.submit(()->{
   try{
    Set<Long> c=dungeon.recover(game.v,cancel);
    if(!cancel.get()&&epoch==generation&&!c.isEmpty()){
     if(dungeonLower.isEmpty())dungeonLower=c;
     else{Set<Long> common=new HashSet<>(dungeonLower);common.retainAll(c);if(!common.isEmpty()){dungeonCorroborated=true;dungeonLower=common;}else{Set<Long> all=new HashSet<>(dungeonLower);all.addAll(c);if(all.size()<=20000)dungeonLower=all;}}
     say("Dungeon search yielded "+c.size()+" possible structure seeds.");
    }
   }catch(Throwable t){if(epoch==generation)say("Dungeon recovery skipped: "+t.getClass().getSimpleName());}
   finally{dungeonRunning.set(false);}
  });
 }
 void launch(LegacyEngine.Evidence e,boolean search){
  final int epoch=generation;final AtomicBoolean cancel=stop;final Set<Long> previous=lower;
  running.set(true);state=search?"Searching structures":"Checking full seed";
  worker.submit(()->{
   try{
    Set<Long> candidates;
    if(search)candidates=LegacyEngine.lower(e,cancel,s->{if(epoch==generation)state=s;});
    else{candidates=new HashSet<>(previous);candidates.removeIf(seed->!LegacyEngine.matches(seed,e.structures)||!LegacyEngine.matchesSlimes(seed,e));}
    if(cancel.get()||epoch!=generation)return;
    lower=candidates;
    if(candidates.isEmpty()){state="No match";say("No matching placements. Rescan or check generation version.");return;}
    if(candidates.size()>256||e.hash==null&&e.biomes.size()<4){state="Collecting more evidence";return;}
    Set<Long> full=ConcurrentHashMap.newKeySet();
    // A valid received hash supplies exact upper-bit validation; do not reject it for mismatched biome models.
    for(long seed48:candidates){
     if(cancel.get())return;
     if(e.hash!=null)full.addAll(SeedMath.fromHash(seed48,e.hash));
     else LongStream.range(0,65536).parallel().forEach(upper->{if(!cancel.get()){long seed=(upper<<48)|seed48;if(LegacyEngine.biomeMatches(seed,e))full.add(seed);}});
    }
    if(!cancel.get()&&epoch==generation){worlds=full;state=full.size()+" full candidates";if(full.isEmpty()&&(e.hash!=null||!dungeonLower.isEmpty())){lower=Collections.emptySet();dungeonLower=Collections.emptySet();dungeonCorroborated=false;}}
   }catch(Throwable t){if(!cancel.get()&&epoch==generation){state="Need more evidence";say("Recovery: "+t.getMessage());}}
   finally{running.set(false);}
  });
 }
 String status(){return "Scanned "+scanned.size()+" chunks; "+evidence.structures.size()+" structures; "+evidence.biomes.size()+" biomes; "+lower.size()+" lower candidates. "+state;}
 void command(String raw){
  if(raw.startsWith("/seedfinder mark ")){
   if(running.get()){say("Wait for the current search or stop it first.");return;}
   try{
    String[] a=raw.substring("/seedfinder mark ".length()).trim().split("\\s+");
    if(a.length!=3)throw new IllegalArgumentException("Use /seedfinder mark <structure> <startChunkX> <startChunkZ>.");
    evidence.structure(a[0],Integer.parseInt(a[1]),Integer.parseInt(a[2]));attemptCount=-1;say("Recorded structure.");
   }catch(IllegalArgumentException ex){say(ex.getMessage());}
   return;
  }

  if(raw.startsWith("/seedfinder slime ")||raw.startsWith("/seedfinder pillars ")){
   if(running.get()){say("Wait for the current search or stop it before adding evidence.");return;}
   try{
    if(raw.startsWith("/seedfinder slime ")){
     String input=raw.substring("/seedfinder slime ".length()).trim();
     if(input.equals("clear")){evidence.slimes.clear();}
     else{
      String[] coords=input.replaceFirst("^mark\\s+","").split("\\s+");
      if(coords.length!=2)throw new IllegalArgumentException("Use /seedfinder slime mark <chunkX> <chunkZ> after confirming a natural underground slime spawn.");
      int x=Integer.parseInt(coords[0]),z=Integer.parseInt(coords[1]);
      if(evidence.slimes.stream().noneMatch(p->p[0]==x&&p[1]==z))evidence.slimes.add(new int[]{x,z});
     }
     say("Confirmed slime chunks: "+evidence.slimes.size());
    }else{
     if(game.v.isOlderThan(ReleaseVersion.v1_9))throw new IllegalArgumentException("Randomized End pillars are supported from 1.9.");
     String input=raw.substring("/seedfinder pillars ".length());
     if(input.trim().equals("clear")){evidence.pillars=null;evidence.pillarSeeds=Collections.emptySet();say("Pillar evidence cleared.");}
     else{
      int[] h=SupplementalEvidence.parseHeights(input);
      Set<Long> ps=new HashSet<>(SeedMath.fromPillarHeights(h));
      if(ps.isEmpty())throw new IllegalArgumentException("These heights do not match vanilla pillars.");
      evidence.pillars=h;evidence.pillarSeeds=Collections.unmodifiableSet(ps);say("End pillar evidence recorded.");
     }
    }
    lower=Collections.emptySet();worlds=Collections.emptySet();attemptCount=-1;validateCount=-1;
   }catch(IllegalArgumentException e){say(e.getMessage());}
   return;
  }
  switch(raw){
   case "/seedfinder":case "/seedfinder start":
    if(game.v.isNewerOrEqualTo(ReleaseVersion.v1_16)){
     cancel();game.tell(RouteAdvice.QUESTION,false);
     game.choice(RouteAdvice.HISTORICAL_NETHER,"/seedfinder start nether");
     game.choice(RouteAdvice.OVERWORLD,"/seedfinder start overworld");
     game.tell(RouteAdvice.HISTORICAL_HINT,false);game.tell(RouteAdvice.INPUT,false);
    }else{start();say(RouteAdvice.OLD);}
    break;
   case "/seedfinder start nether":case "/seedfinder nether":start();say(game.v.isNewerOrEqualTo(ReleaseVersion.v1_16)?"Nether selected: explore warped forests. Overworld structures remain available.":RouteAdvice.OLD);break;
   case "/seedfinder start overworld":case "/seedfinder overworld":start();break;
   case "/seedfinder slime":say("Confirmed slime chunks: "+evidence.slimes.size()+". Use /seedfinder slime mark <chunkX> <chunkZ>.");break;
   case "/seedfinder pillars":say("Optional: /seedfinder pillars <ten cap heights, west first around the End ring> (1.9+).");break;
   case "/seedfinder results":say("Full candidates: "+worlds.size()+" | Lower-48: "+lower.size());if(worlds.size()<=10)say(worlds.toString());break;
   case "/seedfinder status":say(status());break;
   case "/seedfinder stop":cancel();say("Seedfinder stopped.");break;
   case "/seedfinder rescan":scanned.clear();cache.clear();cursor=0;sectionY=-1;say("Rescanning loaded terrain.");break;
   default:say("Use /seedfinder start, status, rescan, results, manual or stop.");break;
  }
 }
}

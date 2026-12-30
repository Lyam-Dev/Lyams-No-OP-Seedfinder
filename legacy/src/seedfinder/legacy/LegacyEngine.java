package seedfinder.legacy;
import seedfinder.math.SeedMath;



import java.util.*;
import seedfinder.shared.MixedSearch;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;
import java.util.stream.LongStream;

/** Vanilla 1.8–1.17 structure placement and layered-biome recovery. */
public final class LegacyEngine {
 public static final long MASK=(1L<<48)-1;
 public static ReleaseVersion version(String s) {
  ReleaseVersion v=ReleaseVersion.fromString(s);
  if(v==null||v.isOlderThan(ReleaseVersion.v1_8)||v.isNewerThan(ReleaseVersion.v1_17_1))throw new IllegalArgumentException("Select a release from 1.8 through 1.17.1");
  return v;
 }
 public static LegacyPlacement feature(String type,ReleaseVersion version){return LegacyPlacement.of(type,version);}
 public static class Sample {
  final String biome; final int x,z;
  Sample(String b,int x,int z){this.biome=BiomeNames.canonical(b);this.x=x;this.z=z;}
 }
 public static class Evidence {
  final ReleaseVersion version; final List<LegacyPlacement.Observation> structures=new ArrayList<>();
  final List<Sample> biomes=new ArrayList<>(); final Set<String> regions=new HashSet<>();
  Long hash, lower; int[] pillars; Set<Long> pillarSeeds=Collections.emptySet(); final List<int[]> slimes=new ArrayList<>();
  Evidence(ReleaseVersion v){version=v;}
  void structure(String type,int x,int z){
   LegacyPlacement.Observation d=feature(type,version).at(x,z);
   MixedSearch.Rule rule=d.rule;
   if(rule==null||!rule.valid())throw new IllegalArgumentException("Not a valid start chunk for "+type+" on "+version);
   String key=d.regionKey();
   if(!regions.add(key))throw new IllegalArgumentException("Duplicate structure region: "+type+" "+x+" "+z);
   structures.add(d);
  }
 }
 static Evidence parse(String version,String lines){
  Evidence e=new Evidence(version(version));
  for(String line:lines.split("\\R")){
   line=line.trim(); if(line.isEmpty()||line.startsWith("#"))continue;
   String[] s=line.split("\\s+");
   switch(s[0]){
    case "structure": if(s.length!=4)throw new IllegalArgumentException(line);e.structure(s[1],Integer.parseInt(s[2]),Integer.parseInt(s[3]));break;
    case "biome": if(s.length!=4)throw new IllegalArgumentException(line);e.biomes.add(new Sample(s[1],Integer.parseInt(s[2]),Integer.parseInt(s[3])));break;
    case "slime": if(s.length!=3)throw new IllegalArgumentException(line);e.slimes.add(new int[]{Integer.parseInt(s[1]),Integer.parseInt(s[2])});break;
    case "lower": e.lower=Long.parseLong(s[1])&MASK;break;
    case "hash": if(e.version.isOlderThan(ReleaseVersion.v1_15))throw new IllegalArgumentException("Seed hash is only supported on 1.15+");e.hash=Long.parseLong(s[1]);break;
    case "pillars": if(e.version.isOlderThan(ReleaseVersion.v1_9)||s.length!=11)throw new IllegalArgumentException("Pillars: ten heights, 1.9+");e.pillars=new int[10];for(int i=0;i<10;i++)e.pillars[i]=Integer.parseInt(s[i+1]);e.pillarSeeds=new HashSet<>(SeedMath.fromPillarHeights(e.pillars));break;
    default:throw new IllegalArgumentException("Unknown observation: "+line);
   }
  }
  return e;
 }
 static boolean matchesSlimes(long seed,Evidence e){
  if(!e.pillarSeeds.isEmpty()&&!e.pillarSeeds.contains(SeedMath.fromStructureSeed(seed)))return false;
  for(int[] p:e.slimes)if(!SeedMath.slime(seed,p[0],p[1]))return false;
  return true;
 }
 static boolean matches(long seed,List<LegacyPlacement.Observation> data){
  for(LegacyPlacement.Observation d:data)if(!d.matches(seed))return false;return true;
 }
 static Set<Long> lower(Evidence e,AtomicBoolean stop,Consumer<String> log){
  Set<Long> found=ConcurrentHashMap.newKeySet();
  if(e.lower!=null){if(matches(e.lower,e.structures)&&matchesSlimes(e.lower,e))found.add(e.lower);return found;}
  double bits=0;
  List<MixedSearch.Rule> rules=new ArrayList<>();
  for(LegacyPlacement.Observation d:e.structures){
   MixedSearch.Rule r=d.rule;if(r!=null&&r.valid()){rules.add(r);bits+=r.info();}
  }
  MixedSearch.Plan plan=MixedSearch.plan(rules,stop::get,status->{});
  if(stop.get())return found;
  if(e.pillars!=null&&(plan.anchor==null||plan.work>MixedSearch.BUDGET)){
   List<Long> ps=SeedMath.fromPillarHeights(e.pillars);
   if(ps.isEmpty())throw new IllegalArgumentException("Pillar heights do not match the vanilla model.");
   if(bits<38)throw new IllegalArgumentException("Add more structure observations (at least 38 structure bits).");
   log.accept("Pillar search: "+ps.size()+" candidates; up to 2^32 structure seeds each.");
   for(long p:ps){if(stop.get())break;final long pillar=p;
    // SeedIterator is not thread-safe; invert the Java RNG state directly.
    LongStream.range(0,1L<<16).parallel().forEach(high->{
      for(long lo=0;lo<65536&&!stop.get();lo++){
       // Second next(32) low 16 bits are the pillar seed. Undo two LCG steps.
       long state=(high<<32)|(pillar<<16)|lo;
       long seed=((((state-11)*0xdfe05bcb1365L-11)*0xdfe05bcb1365L)^0x5deece66dL)&MASK;
       if(matches(seed,e.structures)&&matchesSlimes(seed,e))found.add(seed);
      }
    });
   }
   return found;
  }
  if(plan.anchor==null||plan.work>MixedSearch.BUDGET)
   throw new IllegalArgumentException("More independent structure starts are needed. Add villages, temples, treasure, shipwrecks or exact starts of other supported structures.");
  if(plan.spans.isEmpty())throw new IllegalArgumentException("Conflicting structure observations. Check start chunks and generation version.");
  log.accept("Mixed structure search: "+plan.work+" candidate blocks. CPU runtime varies.");
  AtomicInteger last=new AtomicInteger(-1);
  found.addAll(MixedSearch.solve(plan,stop::get,status->{
   int p=status.percent()/10*10;int prior=last.get();if(p>prior&&last.compareAndSet(prior,p))log.accept("Search: "+p+"%");
  }));
  // Confirm with the version-specific game model as well.
  found.removeIf(seed->!matches(seed,e.structures)||!matchesSlimes(seed,e));
  return found;
 }
 static boolean biomeMatches(long seed,Evidence e){
  VanillaBiomeSampler.Candidate source=VanillaBiomeSampler.forVersion(e.version).open(seed);
  for(Sample s:e.biomes){
   // 1.15+ displayed block biomes use hashed seed Voronoi in vanilla.
   String name=source.at(s.x,s.z);
   if(!Objects.equals(name,s.biome))return false;
  }
  return true;
 }
 static void run(Evidence e,AtomicBoolean stop,Consumer<String> log){
  Set<Long> candidates=lower(e,stop,log);
  if(stop.get()){log.accept("Cancelled.");return;}
  log.accept("48-bit candidates: "+candidates.size());
  if(candidates.isEmpty()){log.accept("No match. Check structure origin chunks and world generation version.");return;}
  if(candidates.size()>256){log.accept("Too many candidates. Add more structures.");return;}
  if(e.hash==null&&e.biomes.size()<4){for(long seed:candidates)log.accept("Structure seed: "+seed);log.accept("Add at least four biome samples, or a 1.15+ seed hash, to recover full seed.");return;}
  Set<Long> worlds=ConcurrentHashMap.newKeySet();
  for(long lower:candidates){
   if(stop.get())break;
   if(e.hash!=null){for(long seed:SeedMath.fromHash(lower,e.hash))if(e.biomes.isEmpty()||biomeMatches(seed,e))worlds.add(seed);}
   else LongStream.range(0,65536).parallel().forEach(upper->{if(!stop.get()){long seed=(upper<<48)|lower;if(biomeMatches(seed,e))worlds.add(seed);}});
  }
  if(stop.get()){log.accept("Cancelled.");return;}
  log.accept("Full 64-bit candidate count: "+worlds.size());
  if(worlds.size()==1)log.accept("Candidate world seed: "+worlds.iterator().next()+" (verify at an independent location).");
  else if(worlds.size()<=32)for(long seed:worlds)log.accept("Candidate: "+seed);
  if(worlds.size()!=1)log.accept("Add more independent biomes or check the observations.");
 }
}

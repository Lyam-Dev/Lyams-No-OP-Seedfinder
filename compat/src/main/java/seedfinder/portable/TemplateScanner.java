package seedfinder.portable;

import java.util.*;
import java.io.*;
import java.util.zip.GZIPInputStream;
import java.util.concurrent.ConcurrentHashMap;

/** Derives signatures from the installed local game's NBT. Never ships game assets.
 * The access object exposes only the client's already-loaded chunk snapshots. */
final class TemplateScanner {
 enum Family{VILLAGE,PORTAL,OCEAN,ANCIENT,SHIP,TRIAL,MANSION,IGLOO,OUTPOST,ENDCITY,BASTION,TRAIL}
 record Pos(int x,int y,int z){
  Pos add(Pos p){return new Pos(x+p.x,y+p.y,z+p.z);}
  Pos sub(Pos p){return new Pos(x-p.x,y-p.y,z-p.z);}
  long dist(Pos p){return (long)(x-p.x)*(x-p.x)+(long)(y-p.y)*(y-p.y)+(long)(z-p.z)*(z-p.z);}
 }
 record Mark(Pos pos,String group){}
 record Anchor(String group,int x,int z){}
 record Fingerprint(String type,Pos anchor,List<Mark> marks){}
 record Found(StructureSearch.Observation observation,int y){}
 interface Access{
  Object[] sections() throws Exception;
  int minY();
  boolean couldContain(Object section) throws Exception;
  String groupAt(Object section,int x,int y,int z) throws Exception;
  String groupAt(int x,int y,int z) throws Exception;
 }
 final Map<Anchor,List<Fingerprint>> index=new HashMap<>();
 final Set<String> anchorGroups=new HashSet<>();
 final Set<String> families=new TreeSet<>();
 int templates;
 final GameVersion version;
 final Map<Object,String> groupCache=new ConcurrentHashMap<>();
 TemplateScanner(GameVersion version){
  this.version=version;
  for(Family f:Family.values()){
   String type=type(f);
   try{StructureSearch.feature(type,version);}catch(RuntimeException ex){continue;}
   String[] paths=switch(f){case VILLAGE->TemplatePaths.VILLAGE;case PORTAL->TemplatePaths.PORTAL;case OCEAN->TemplatePaths.OCEAN;case ANCIENT->TemplatePaths.ANCIENT;case SHIP->TemplatePaths.SHIP;case TRIAL->TemplatePaths.TRIAL;case MANSION->TemplatePaths.MANSION;case IGLOO->new String[]{"igloo/top"};case OUTPOST->new String[]{"pillager_outpost/watchtower"};case ENDCITY->new String[]{"end_city/base_floor"};case BASTION->new String[]{"bastion/units/air_base","bastion/hoglin_stable/air_base","bastion/treasure/big_air_full","bastion/bridge/starting_pieces/entrance_base"};case TRAIL->new String[]{"trail_ruins/tower/tower_1","trail_ruins/tower/tower_2","trail_ruins/tower/tower_3","trail_ruins/tower/tower_4","trail_ruins/tower/tower_5"};};
   for(String path:paths)try{if(load(f,path)){templates++;families.add(type);}}catch(Exception ignored){}
  }
 }
 static String type(Family f){return switch(f){case VILLAGE->"village";case PORTAL->"ruined_portal";case OCEAN->"ocean_ruin";case ANCIENT->"ancient_city";case SHIP->"shipwreck";case TRIAL->"trial_chambers";case MANSION->"mansion";case IGLOO->"igloo";case OUTPOST->"pillager_outpost";case ENDCITY->"end_city";case BASTION->"bastion";case TRAIL->"trail_ruins";};}
 static String blockName(Object block){
  String name=block.toString();int start=name.indexOf('{'),end=name.lastIndexOf('}');
  if(start>=0&&end>start)name=name.substring(start+1,end);
  return name.startsWith("minecraft:")?name.substring(10):"";
 }
 String blockGroup(Object block){
  return groupCache.computeIfAbsent(block,b->{String name=blockName(b);if(name.isEmpty())return "";String g=group(name);return g==null?"":g;});
 }
 static Object readTag(DataInputStream in,int tag)throws IOException{
  return switch(tag){
   case 1->in.readByte();case 2->in.readShort();case 3->in.readInt();case 4->in.readLong();case 5->in.readFloat();case 6->in.readDouble();
   case 7->{int n=length(in);byte[] a=new byte[n];in.readFully(a);yield a;}
   case 8->in.readUTF();
   case 9->{int t=in.readUnsignedByte(),n=length(in);List<Object> r=new ArrayList<>(n);for(int i=0;i<n;i++)r.add(readTag(in,t));yield r;}
   case 10->{Map<String,Object> map=new HashMap<>();for(;;){int t=in.readUnsignedByte();if(t==0)break;String key=in.readUTF();map.put(key,readTag(in,t));}yield map;}
   case 11->{int n=length(in);int[] a=new int[n];for(int i=0;i<n;i++)a[i]=in.readInt();yield a;}
   case 12->{int n=length(in);long[] a=new long[n];for(int i=0;i<n;i++)a[i]=in.readLong();yield a;}
   default->throw new IOException("Unsupported NBT tag "+tag);
  };
 }
 static int length(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>2_000_000)throw new IOException("Invalid NBT length");return n;}
 @SuppressWarnings("unchecked") static Map<String,Object> compound(Object o){return o instanceof Map?(Map<String,Object>)o:Map.of();}
 static List<?> list(Object o){return o instanceof List?(List<?>)o:List.of();}
 static Pos pos(Object o){if(o instanceof int[] a)return new Pos(a[0],a[1],a[2]);var l=list(o);return new Pos(((Number)l.get(0)).intValue(),((Number)l.get(1)).intValue(),((Number)l.get(2)).intValue());}
 static Map<String,Object> read(String path)throws IOException{
  InputStream stream=TemplateScanner.class.getClassLoader().getResourceAsStream("data/minecraft/structure/"+path+".nbt");
  if(stream==null)stream=TemplateScanner.class.getClassLoader().getResourceAsStream("data/minecraft/structures/"+path+".nbt");
  if(stream==null)return Map.of();
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))){
   if(in.readUnsignedByte()!=10)throw new IOException("Expected compound");in.readUTF();return compound(readTag(in,10));
  }
 }
 static Pos transform(Pos p,boolean mirror,int rot,Pos pivot){
  int x=mirror?-p.x:p.x,z=p.z,i=pivot.x,k=pivot.z;
  return switch(rot){
   case 1->new Pos(i+k-z,p.y,k-i+x);
   case 2->new Pos(2*i-x,p.y,2*k-z);
   case 3->new Pos(i-k+z,p.y,i+k-x);
   default->new Pos(x,p.y,z);
  };
 }
 boolean load(Family family,String path)throws IOException {
  var tag=read(path);if(tag.isEmpty())return false;
  List<?> palette=list(tag.get("palette"));if(palette.isEmpty()){var palettes=list(tag.get("palettes"));if(palettes.isEmpty())return false;palette=list(palettes.get(0));}
  Pos size=pos(tag.get("size"));
  Pos zero=new Pos(0,0,0);
  Pos pivot=family==Family.PORTAL?new Pos(size.x/2,0,size.z/2):family==Family.SHIP?new Pos(4,0,15):family==Family.IGLOO?new Pos(3,0,5):zero;
  List<Mark> all=new ArrayList<>();Pos named=null;
  for(Object b:list(tag.get("blocks"))){
   var item=compound(b);Pos p=pos(item.get("pos"));var state=compound(palette.get(((Number)item.get("state")).intValue()));
   String name=String.valueOf(state.getOrDefault("Name",state.getOrDefault("id","")));
   if(family==Family.ANCIENT&&name.equals("minecraft:jigsaw")&&"minecraft:city_anchor".equals(compound(item.get("nbt")).get("name")))named=p;
   String g=group(name);if(g!=null&&!g.isBlank())all.add(new Mark(p,g));
  }
  if((family==Family.ANCIENT&&named==null)||all.size()<16)return false;
  Map<String,Integer> frequency=new HashMap<>();all.forEach(m->frequency.merge(m.group,1,Integer::sum));
  List<Mark> anchors=all.stream().filter(m->preferred(family,m.group)>0).sorted(Comparator.<Mark>comparingInt(m->preferred(family,m.group)).reversed().thenComparingInt(m->frequency.get(m.group))).toList();
  if(anchors.isEmpty())return false;
  Mark a=anchors.get(0),a2=anchors.stream().max(Comparator.comparingLong(m->m.pos.dist(a.pos))).orElse(a);
  List<Mark> samples=new ArrayList<>();samples.add(a);if(!a2.equals(a))samples.add(a2);
  Set<String> used=new HashSet<>();used.add(a.group);used.add(a2.group);
  double[] nearest=new double[all.size()];Arrays.fill(nearest,Double.POSITIVE_INFINITY);
  boolean[] picked=new boolean[all.size()];
  for(Mark first:samples)for(int j=0;j<all.size();j++){Mark m=all.get(j);if(m.equals(first))picked[j]=true;nearest[j]=Math.min(nearest[j],m.pos.dist(first.pos));}
  while(samples.size()<30&&samples.size()<all.size()){
   int best=-1;double score=-1;
   for(int j=0;j<all.size();j++){if(picked[j])continue;Mark m=all.get(j);double s=nearest[j]+(used.contains(m.group)?0:100)+Math.min(20,100.0/frequency.get(m.group));if(s>score){score=s;best=j;}}
   if(best<0)break;Mark m=all.get(best);picked[best]=true;samples.add(m);used.add(m.group);
   for(int j=0;j<all.size();j++)nearest[j]=Math.min(nearest[j],all.get(j).pos.dist(m.pos));
  }
  if(used.size()<3)return false;
  for(boolean mirror:family==Family.PORTAL?new boolean[]{false,true}:new boolean[]{false})for(int rot=0;rot<4;rot++){
   Pos shift=named==null?zero:transform(named,mirror,rot,pivot);
   Pos offset=family==Family.ENDCITY?new Pos(7,0,7):family==Family.MANSION?new Pos(7,0,7).add(transform(new Pos(-9,0,0),false,rot,zero)):zero;
   List<Mark> transformed=new ArrayList<>();
   for(Mark m:samples)transformed.add(new Mark(transform(m.pos,mirror,rot,pivot).sub(shift).add(offset),m.group));
   for(int ai=0;ai<Math.min(2,transformed.size());ai++){
    Mark anchor=transformed.get(ai);
    Anchor key=new Anchor(anchor.group,anchor.pos.x&15,anchor.pos.z&15);
    index.computeIfAbsent(key,k->new ArrayList<>()).add(new Fingerprint(type(family),anchor.pos,transformed));anchorGroups.add(anchor.group);
   }
  }
  return true;
 }
 List<Found> scan(int cx,int cz,Access access)throws Exception{
  if(index.isEmpty())return List.of();
  var found=new LinkedHashMap<StructureSearch.Observation,Found>();
  Object[] sections=access.sections();
  for(int si=0;si<sections.length;si++){
   var section=sections[si];if(!access.couldContain(section))continue;
   int by=access.minY()+16*si;
   for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
    var anchors=index.get(new Anchor(access.groupAt(section,x,y,z),x,z));if(anchors==null)continue;
    Pos p=new Pos((cx<<4)+x,by+y,(cz<<4)+z);
    Map<StructureSearch.Observation,Found> hit=new HashMap<>();
    for(Fingerprint fp:anchors){
     Pos origin=p.sub(fp.anchor);if((origin.x&15)!=0||(origin.z&15)!=0)continue;
     var observation=new StructureSearch.Observation(fp.type,origin.x>>4,origin.z>>4);
     var rule=StructureSearch.rule(observation,version);if(rule==null||!rule.valid())continue;
     if(found.containsKey(observation))continue;
     int matches=0,miss=0,maxMiss=fp.marks.size()/6;Set<String> groups=new HashSet<>();
     for(Mark m:fp.marks){Pos q=origin.add(m.pos);String actual=access.groupAt(q.x,q.y,q.z);
      if(actual==null){miss=maxMiss+1;break;}
      if(m.group.equals(actual)){matches++;groups.add(m.group);}else if(++miss>maxMiss)break;
     }
     if(matches>=16&&groups.size()>=3&&miss<=maxMiss)hit.put(observation,new Found(observation,origin.y));
    }
    if(hit.size()==1)found.putAll(hit);
   }
  }
  return new ArrayList<>(found.values());
 }
 private static String group(String n){
  n=n.replace("minecraft:","");
  if(n.equals("air")||n.equals("cave_air")||n.equals("void_air")||n.equals("structure_void")||n.equals("structure_block")||n.equals("jigsaw")||n.equals("water")||n.equals("lava")||n.equals("sand")||n.equals("gravel")||n.equals("dirt")||n.equals("grass_block")||n.equals("snow")||n.equals("netherrack")||n.equals("stone")||n.equals("deepslate")||n.equals("bedrock")||n.endsWith("_leaves")||n.endsWith("_sapling")||n.endsWith("_flower")||n.contains("grass")||n.contains("vine")||n.equals("sculk")||n.equals("sculk_vein")||n.equals("cobweb")||n.contains("candle")||n.contains("torch")||n.contains("wheat")||n.equals("carrots")||n.equals("potatoes")||n.equals("farmland"))return null;
  if(n.equals("obsidian")||n.equals("crying_obsidian"))return "obsidian";
  if(n.equals("reinforced_deepslate"))return n;
  if(n.equals("mossy_cobblestone"))return "cobblestone";
  if(n.equals("stone_bricks")||n.equals("cracked_stone_bricks")||n.equals("mossy_stone_bricks"))return "stone_bricks";
  if(n.equals("deepslate_bricks")||n.equals("cracked_deepslate_bricks"))return "deepslate_bricks";
  if(n.equals("deepslate_tiles")||n.equals("cracked_deepslate_tiles"))return "deepslate_tiles";
  if(n.contains("copper")&&n.contains("bulb"))return "copper_bulb";
  for(String wood:List.of("oak","spruce","birch","jungle","acacia","dark_oak","mangrove","cherry","pale_oak","bamboo")){
   if(n.startsWith(wood+"_")){
    String suffix=n.substring(wood.length()+1);
    if(List.of("planks","stairs","slab","trapdoor","fence","fence_gate","log","wood","door").contains(suffix))return "wood_"+suffix;
   }
  }
  return n;
 }
 private static int preferred(Family f,String s){
  return switch(f){
   case VILLAGE->s.equals("bell")?100:s.equals("hay_block")?70:s.equals("lantern")?60:0;
   case PORTAL->s.equals("obsidian")?100:0;
   case OCEAN->s.equals("chiseled_sandstone")||s.equals("chiseled_stone_bricks")?100:s.equals("sea_lantern")?90:s.equals("stone_bricks")||s.equals("cut_sandstone")?60:0;
   case ANCIENT->s.equals("reinforced_deepslate")?100:0;
   case SHIP->s.equals("wood_trapdoor")?100:s.equals("wood_fence")?80:s.equals("wood_stairs")?60:0;
   case MANSION->s.equals("wood_fence")?100:s.equals("wood_stairs")?80:s.equals("glass_pane")?60:0;
   case TRIAL->s.equals("vault")?100:s.equals("copper_bulb")?90:s.equals("chiseled_tuff")?60:0;
   case IGLOO->s.equals("crafting_table")?100:s.equals("furnace")?90:s.equals("snow_block")?30:0;
   case OUTPOST->s.equals("chest")?100:s.equals("wood_fence")?60:0;
   case ENDCITY->s.equals("purpur_pillar")?100:s.equals("end_stone_bricks")?80:s.equals("purpur_stairs")?60:0;
   case BASTION->s.equals("gilded_blackstone")?100:s.equals("chiseled_polished_blackstone")?95:s.equals("polished_blackstone_bricks")?80:s.contains("blackstone")?40:0;
   case TRAIL->s.equals("suspicious_gravel")?100:s.contains("glazed_terracotta")?95:s.contains("terracotta")?80:s.equals("mud_bricks")?60:0;
  };
 }
}

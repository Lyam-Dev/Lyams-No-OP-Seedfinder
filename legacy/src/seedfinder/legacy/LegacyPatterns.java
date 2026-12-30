package seedfinder.legacy;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Sparse exact-origin signatures, read only from the installed game's local templates. */
final class LegacyPatterns {
 interface Blocks { String at(int x,int y,int z)throws Exception; }
 interface Sink { void found(String type,int cx,int cz,int y); }
 static final class Mark {
  final int x,y,z;final String name;
  Mark(int x,int y,int z,String n){this.x=x;this.y=y;this.z=z;name=n;}
 }
 static final class Pattern {
  final String type;final List<Mark> marks;final Mark anchor;final int ox,oz,lo,hi,miss;
  Pattern(String type,List<Mark> marks,int ox,int oz,int lo,int hi,int miss){
   this.type=type;this.marks=marks;anchor=marks.get(0);this.ox=ox;this.oz=oz;this.lo=lo;this.hi=hi;this.miss=miss;
  }
 }
 final Map<Integer,Map<String,List<Pattern>>> index=new HashMap<>();
 final Set<String> families=new TreeSet<>();int templates;
 final ReleaseVersion v;
 LegacyPatterns(ReleaseVersion v){
  this.v=v;
  addProcedural();
  load("igloo",new String[]{"igloo/top","igloo/igloo_top"});
  load("mansion",LegacyTemplatePaths.MANSION);
  load("shipwreck",LegacyTemplatePaths.SHIP);
  load("ocean_ruin",LegacyTemplatePaths.OCEAN);
  if(v.isNewerOrEqualTo(ReleaseVersion.v1_14)){load("village",LegacyTemplatePaths.VILLAGE);load("pillager_outpost",new String[]{"pillager_outpost/watchtower","pillager_outpost/watchtower_overgrown"});}
  load("ruined_portal",LegacyTemplatePaths.PORTAL);
  load("end_city",new String[]{"endcity/base_floor","end_city/base_floor"});
 }
 boolean available(String type){try{LegacyEngine.feature(type,v);return true;}catch(Exception e){return false;}}
 void add(Pattern p){
  if(!available(p.type))return;
  int k=(p.anchor.x&15)|((p.anchor.z&15)<<4);
  index.computeIfAbsent(k,i->new HashMap<>()).computeIfAbsent(p.anchor.name,n->new ArrayList<>()).add(p);
  families.add(p.type);
 }
 static Mark m(int x,int y,int z,String n){return new Mark(x,y,z,n);}
 void addProcedural(){
  List<Mark> desert=new ArrayList<>();desert.add(m(10,0,10,"blue_terracotta"));
  for(int[] a:new int[][]{{2,0},{-2,0},{0,2},{0,-2},{1,1},{1,-1},{-1,1},{-1,-1},{3,0},{-3,0},{0,3},{0,-3}})
   desert.add(m(10+a[0],0,10+a[1],"orange_terracotta"));
  add(new Pattern("desert_temple",desert,0,0,20,180,0));
  for(int r=0;r<4;r++){
   List<Mark> j=new ArrayList<>();
   j.add(m(1,-3,8,"tripwire_hook"));j.add(m(4,-3,8,"tripwire_hook"));j.add(m(2,-3,8,"tripwire"));j.add(m(3,-3,8,"tripwire"));j.add(m(5,-3,7,"redstone_wire"));j.add(m(5,-3,6,"redstone_wire"));j.add(m(7,-3,1,"tripwire_hook"));j.add(m(7,-3,5,"tripwire_hook"));for(int z=2;z<=4;z++)j.add(m(7,-3,z,"tripwire"));
   add(new Pattern("jungle_temple",orientPiece(j,r,12,15),0,0,20,180,0));
   List<Mark> h=Arrays.asList(m(4,2,6,"cauldron"),m(3,2,6,"crafting_table"),m(1,1,1,"wood_planks"),m(5,1,6,"wood_planks"),m(1,0,2,"wood_log"),m(5,0,2,"wood_log"));
   add(new Pattern("swamp_hut",orientPiece(h,r,7,9),0,0,45,100,0));
  }
  // Exact old village well: 6x6 start piece anchored at chunk +2,+2.
  if(v.isOlderThan(ReleaseVersion.v1_14))for(String stone:Arrays.asList("cobblestone","sandstone")){
   List<Mark> well=new ArrayList<>();
   // Inner two-by-two water shaft at local piece coordinates 2..3, with ring around it.
   well.add(m(4,-1,4,"water"));well.add(m(5,-1,4,"water"));well.add(m(4,-1,5,"water"));well.add(m(5,-1,5,"water"));
   for(int i=3;i<=6;i++){well.add(m(i,0,3,stone));well.add(m(i,0,6,stone));}
   for(int i=4;i<=5;i++){well.add(m(3,0,i,stone));well.add(m(6,0,i,stone));}
   for(int x:new int[]{3,6})for(int z:new int[]{3,6}){well.add(m(x,1,z,"wood_fence"));well.add(m(x,2,z,"wood_fence"));}
   for(int x=3;x<=6;x++)for(int z=3;z<=6;z++)well.add(m(x,3,z,stone));
   // No evidence unless the full distinctive ring, pillars and roof match.
   add(new Pattern("village",well,0,0,45,160,0));
  }
  // Treasure is only accepted at the exact vanilla chunk-local start coordinate.
  if(v.isNewerOrEqualTo(ReleaseVersion.v1_13))for(String cover:Arrays.asList("sand","gravel")){
   List<Mark> t=Arrays.asList(m(9,0,9,"chest"),m(9,1,9,cover),m(8,0,9,cover),m(10,0,9,cover),m(9,0,8,cover),m(9,0,10,cover));
   add(new Pattern("buried_treasure",t,0,0,20,85,0));
  }
  // The central monument roof is a unique orientation-independent 8x8 fingerprint.
  List<Mark> roof=new ArrayList<>();
  for(int i=0;i<4;i++){
   int x=i>=2?7:0,z=i%2==0?0:7;
   for(int y=0;y<3;y++)roof.add(m(x,y,z,"prismarine_bricks"));
   roof.add(m(i>=2?6:1,3,i%2==0?1:6,"prismarine_bricks"));
   int xx=i>=2?5:2,zz=i%2==0?2:5;
   roof.add(m(xx,4,zz,"prismarine_bricks"));roof.add(m(xx,3,zz,"sea_lantern"));
  }
  for(int x=2;x<=5;x++)for(int z=2;z<=5;z++)if((x==2||x==5)^(z==2||z==5))roof.add(m(x,4,z,"prismarine"));
  // Central roof origin can be within the preceding chunk; exact start +1,+1.
  for(int x=0;x<16;x++)for(int z=0;z<16;z++){
   List<Mark> marks=new ArrayList<>();for(Mark a:roof)marks.add(m(a.x+x,a.y,a.z+z,a.name));
   add(new Pattern("monument",marks,1,1,56,56,0));
  }
 }
 static List<Mark> orientPiece(List<Mark> input,int r,int width,int depth){
  List<Mark> out=new ArrayList<>();for(Mark a:input){int x=a.x,z=a.z;switch(r){case 1:z=depth-1-a.z;break;case 2:x=depth-1-a.z;z=a.x;break;case 3:x=a.z;z=a.x;break;}out.add(m(x,a.y,z,a.name));}return out;
 }
 void scanSection(int cx,int cz,int sy,Blocks blocks,Sink sink)throws Exception{
  int xx=cx<<4,zz=cz<<4,by=sy<<4;
  Set<String> accepted=new HashSet<>();
  for(Map.Entry<Integer,Map<String,List<Pattern>>> cell:index.entrySet()){
   int lx=cell.getKey()&15,lz=cell.getKey()>>4;
   Map<String,List<Pattern>> names=cell.getValue();
   int min=256,max=-1;
   for(List<Pattern> ps:names.values())for(Pattern p:ps){min=Math.min(min,p.lo+p.anchor.y);max=Math.max(max,p.hi+p.anchor.y);}
   for(int y=Math.max(by,min);y<=Math.min(by+15,max);y++){
    List<Pattern> ps=names.get(blocks.at(xx+lx,y,zz+lz));if(ps==null)continue;
    Map<String,int[]> hits=new LinkedHashMap<>();
    for(Pattern p:ps){
     int x=xx+lx-p.anchor.x,z=zz+lz-p.anchor.z,originY=y-p.anchor.y;
     if(originY<p.lo||originY>p.hi)continue;
     int sx=(x>>4)+p.ox,sz=(z>>4)+p.oz;
     String key=p.type+":"+sx+":"+sz;
     if(accepted.contains(key))continue;
     int miss=0,matches=0;
     for(Mark mark:p.marks){String got=blocks.at(x+mark.x,originY+mark.y,z+mark.z);if(got==null){miss=p.miss+1;break;}if(!got.equals(mark.name)&&!(got.equals("mossy_cobblestone")&&mark.name.equals("cobblestone"))){if(++miss>p.miss)break;}else matches++;}
     if(miss<=p.miss&&matches>=p.marks.size()-p.miss)hits.put(key,new int[]{sx,sz,originY});
    }
    if(hits.size()==1){Map.Entry<String,int[]> hit=hits.entrySet().iterator().next();int[] h=hit.getValue();accepted.add(hit.getKey());sink.found(hit.getKey().split(":")[0],h[0],h[1],h[2]);}
   }
  }
 }
 void load(String type,String[] paths){
  if(!available(type))return;
  for(String path:paths)try{if(template(type,path))templates++;}catch(Exception ignored){}
 }
 @SuppressWarnings("unchecked") static Map<String,Object> map(Object o){return o instanceof Map?(Map<String,Object>)o:Collections.emptyMap();}
 static List<?> list(Object o){return o instanceof List?(List<?>)o:Collections.emptyList();}
 static int[] pos(Object o){List<?> l=list(o);return new int[]{((Number)l.get(0)).intValue(),((Number)l.get(1)).intValue(),((Number)l.get(2)).intValue()};}
 static Object read(DataInputStream in,int t)throws IOException{
  switch(t){
   case 1:return in.readByte();case 2:return in.readShort();case 3:return in.readInt();case 4:return in.readLong();case 5:return in.readFloat();case 6:return in.readDouble();case 8:return in.readUTF();
   case 7:{byte[] a=new byte[length(in)];in.readFully(a);return a;}
   case 9:{int type=in.readUnsignedByte(),n=length(in);List<Object> l=new ArrayList<>();for(int i=0;i<n;i++)l.add(read(in,type));return l;}
   case 10:{Map<String,Object> m=new HashMap<>();for(int type;(type=in.readUnsignedByte())!=0;)m.put(in.readUTF(),read(in,type));return m;}
   case 11:{int[] a=new int[length(in)];for(int i=0;i<a.length;i++)a[i]=in.readInt();return a;}
   case 12:{long[] a=new long[length(in)];for(int i=0;i<a.length;i++)a[i]=in.readLong();return a;}
   default:throw new IOException("NBT tag "+t);
  }
 }
 static int length(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>1000000)throw new IOException("NBT size");return n;}
 static Map<String,Object> readTemplate(String path)throws IOException{
  InputStream s=null;for(String prefix:Arrays.asList("data/minecraft/structures/","data/minecraft/structure/","assets/minecraft/structures/")){s=LegacyPatterns.class.getClassLoader().getResourceAsStream(prefix+path+".nbt");if(s!=null)break;}
  if(s==null)return Collections.emptyMap();
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(s)))){if(in.readUnsignedByte()!=10)return Collections.emptyMap();in.readUTF();return map(read(in,10));}
 }
 boolean template(String type,String path)throws IOException{
  Map<String,Object> n=readTemplate(path);if(n.isEmpty())return false;
  List<?> pal=list(n.get("palette"));if(pal.isEmpty()){List<?> pp=list(n.get("palettes"));if(pp.isEmpty())return false;pal=list(pp.get(0));}
  int[] size=pos(n.get("size"));List<Mark> all=new ArrayList<>();
  for(Object b:list(n.get("blocks"))){Map<String,Object> item=map(b);int[] p=pos(item.get("pos"));Map<String,Object> state=map(pal.get(((Number)item.get("state")).intValue()));
   String name=group(String.valueOf(state.get("Name")),map(state.get("Properties")));if(name!=null)all.add(m(p[0],p[1],p[2],name));}
  if(all.size()<16)return false;
  Map<String,Integer> freq=new HashMap<>();for(Mark a:all)freq.merge(a.name,1,Integer::sum);
  List<Mark> anchors=new ArrayList<>();for(Mark a:all)if(preferred(type,a.name)>0)anchors.add(a);
  anchors.sort(Comparator.<Mark>comparingInt(a->preferred(type,a.name)).reversed().thenComparingInt(a->freq.get(a.name)));
  if(anchors.isEmpty())return false;
  Mark first=anchors.get(0);List<Mark> picked=new ArrayList<>();picked.add(first);
  Set<String> names=new HashSet<>();names.add(first.name);
  while(picked.size()<28&&picked.size()<all.size()){
   Mark best=null;long score=-1;
   for(Mark a:all){if(picked.contains(a))continue;long near=Long.MAX_VALUE;for(Mark b:picked){long d=(a.x-b.x)*(long)(a.x-b.x)+(a.y-b.y)*(long)(a.y-b.y)+(a.z-b.z)*(long)(a.z-b.z);near=Math.min(near,d);}long val=near+(names.contains(a.name)?0:100);if(val>score){best=a;score=val;}}
   if(best==null)break;picked.add(best);names.add(best.name);
  }
  if(names.size()<3)return false;
  int px=type.equals("ruined_portal")?size[0]/2:type.equals("shipwreck")?4:type.equals("igloo")?3:0;
  int pz=type.equals("ruined_portal")?size[2]/2:type.equals("shipwreck")?15:type.equals("igloo")?5:0;
  for(int r=0;r<4;r++)for(boolean mirror:type.equals("ruined_portal")?new boolean[]{false,true}:new boolean[]{false}){
   List<Mark> marks=new ArrayList<>();
   int mx=type.equals("end_city")?7:0,mz=mx;if(type.equals("mansion")){int[] offset=rotate(-9,0,0,0,r,false);mx=7+offset[0];mz=7+offset[1];}
   for(Mark a:picked){int[] q=rotate(a.x,a.z,px,pz,r,mirror);marks.add(m(q[0]+mx,a.y,q[1]+mz,a.name));}
   add(new Pattern(type,marks,0,0,0,220,Math.min(3,marks.size()/7)));
  }
  return true;
 }
 static int[] rotate(int x,int z,int px,int pz,int r,boolean mirror){if(mirror)x=-x;switch(r){case 1:return new int[]{px+pz-z,pz-px+x};case 2:return new int[]{2*px-x,2*pz-z};case 3:return new int[]{px-pz+z,px+pz-x};default:return new int[]{x,z};}}
 static int preferred(String t,String n){
  if(t.equals("end_city"))return n.equals("purpur_pillar")?100:n.equals("end_stone_bricks")||n.equals("end_bricks")?80:n.equals("purpur_stairs")?60:0;
  if(t.equals("igloo"))return n.equals("crafting_table")?100:n.equals("furnace")?90:n.equals("snow_block")?30:0;
  if(t.equals("village"))return n.equals("bell")?100:n.equals("hay_block")?70:n.equals("lantern")?60:0;
  if(t.equals("ruined_portal"))return n.equals("obsidian")?100:0;
  if(t.equals("ocean_ruin"))return n.equals("chiseled_sandstone")||n.equals("chiseled_stone_bricks")?100:n.equals("sea_lantern")?90:n.equals("stone_bricks")?60:0;
  if(t.equals("pillager_outpost"))return n.equals("chest")?100:n.equals("wood_fence")?60:0;
  return n.equals("wood_trapdoor")?100:n.equals("wood_fence")?80:n.equals("wood_stairs")?60:0;
 }
 static String group(String raw,Map<String,Object> props){
  String n=raw.replace("minecraft:","");
  if(n.equals("stained_hardened_clay")){String c=String.valueOf(props.get("color"));n=c+"_terracotta";}
  if(n.equals("stonebrick")){String variant=String.valueOf(props.get("variant"));n=variant.contains("chiseled")?"chiseled_stone_bricks":"stone_bricks";}
  if(n.equals("prismarine")){String variant=String.valueOf(props.get("variant"));if(variant.contains("brick"))n="prismarine_bricks";else if(variant.contains("dark"))n="dark_prismarine";}
  if(n.equals("snow"))n="snow_block";
  if(n.equals("planks")||n.equals("log")||n.equals("log2")||n.equals("fence")||n.equals("wooden_door")||n.equals("wooden_slab")||n.equals("trapdoor"))return "wood_"+(n.equals("log2")?"log":n.replace("wooden_",""));
  if(n.equals("cobblestone_wall")||n.equals("mossy_cobblestone"))return n.equals("mossy_cobblestone")?"cobblestone":n;
  if(n.equals("crying_obsidian"))return "obsidian";
  if(n.equals("mossy_stone_bricks")||n.equals("cracked_stone_bricks"))return "stone_bricks";
  for(String w:Arrays.asList("oak","spruce","birch","jungle","acacia","dark_oak"))if(n.startsWith(w+"_")){
   String suffix=n.substring(w.length()+1);if(Arrays.asList("planks","stairs","slab","trapdoor","fence","fence_gate","log","wood","door").contains(suffix))return "wood_"+suffix;}
  if(Arrays.asList("air","cave_air","void_air","structure_void","structure_block","jigsaw","water","flowing_water","lava","flowing_lava","sand","gravel","dirt","grass","grass_block","stone","netherrack","bedrock","snow_layer").contains(n)||n.contains("leaves")||n.contains("torch")||n.contains("vine")||n.contains("flower")||n.contains("sapling"))return null;
  return n;
 }
 static String runtimeGroup(String n,int meta){
  n=n.replace("minecraft:","");
  if(n.equals("stained_hardened_clay"))return meta==1?"orange_terracotta":meta==11?"blue_terracotta":"terracotta";
  if(n.equals("prismarine"))return meta==1?"prismarine_bricks":meta==2?"dark_prismarine":"prismarine";
  if(n.equals("stonebrick"))return meta==3?"chiseled_stone_bricks":"stone_bricks";
  if(n.equals("sandstone")&&meta==1)return "chiseled_sandstone";
  if(n.equals("flowing_water"))return "water";
  if(n.equals("mossy_cobblestone"))return n;
  if(n.equals("mob_spawner"))return "spawner";
  String g=group(n,Collections.emptyMap());return g==null?n:g;
 }
}

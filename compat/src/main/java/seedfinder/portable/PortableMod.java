package seedfinder.portable;
import seedfinder.shared.RouteAdvice;
import seedfinder.shared.ChatTheme;
import seedfinder.shared.SupplementalEvidence;
import com.mojang.brigadier.arguments.StringArgumentType;
import seedfinder.math.SeedMath;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import seedfinder.bedrock.BedrockMath;
import seedfinder.bedrock.GpuSearch;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.LongConsumer;
import static seedfinder.bedrock.BedrockMath.*;

/**
 * Reflection adapter for the common Fabric lifecycle and command events.
 * Intermediary names verified in Yarn 1.18.2 and 1.21.11. Uses official
 * names in 26.x. Unknown mappings fail visibly, not with silent fake results.
 */
public final class PortableMod implements ClientModInitializer {
 private static final System.Logger LOG=System.getLogger("Lyam's No-OP seedfinder");
 private Session session=new Session();
 private boolean official;
 private MappingResolver mappings;
 private Method worldKey,keyId,chunkPos,getBlockState,stateBlock,chunkMinY,chunkX,chunkZ;
 private Field fieldX,fieldZ;
 private Constructor<?> blockPos;
 private Object bedrock,obsidian;
 private Method textLiteral, connection;
 private Object lastConnection;
 private static PortableMod instance;
 private final CommandDispatcher<Object> localCommands=new CommandDispatcher<>();
 private Constructor<?> legacyText;
 private boolean disabled=false;
 private String version;
 private Object client, fullStatus, blue, orange;
 private Field clientWorld, clientPlayer;
 private Method chunkManager, loadedChunk, playerX, playerZ, systemMessage, overlayMessage, oldNoise;
 private boolean guide, structuresOnly, attempted, announced, validating;
 private String previous="";
 private int ticks, cursor, centerX=Integer.MIN_VALUE, centerZ=Integer.MIN_VALUE;
 private final List<int[]> offsets=new ArrayList<>();
 private final Set<String> structureScans=new HashSet<>();
 private final Set<StructureSearch.Observation> observed=new LinkedHashSet<>();
 private GameVersion model;
 private int surveyWork;
 private Method sections,sectionContains,sectionBlock,playerY,particle,playerYaw,heightAt;
 private Method gizmoScope,gizmoBox,gizmoStyle,gizmoTop;
 private Constructor<?> aabb;
 private Object surfaceHeight;
 private boolean gizmos;
 private int[] highlight;
 private boolean highlightPortal;
 private final Set<Long> walked=new HashSet<>();
 private final Set<Long> reached=new HashSet<>();
 private final Set<String> skippedOld=new HashSet<>();
 private Object portal,outlineParticle,hook,wire,redstone,stairs,table,cauldron,planks,log;
 private final Set<String> portalScans=new HashSet<>();
 private final List<int[]> portals=new ArrayList<>();
 private Object previousWorld;
 private int[] surveyTarget;
 private boolean landmarks;
 private TemplateScanner templates;
 private Method biomeManager,biomeAt,biomeKey;
 private Object treasureChest,prismarineBricks;
 private Field zoomSeed;
 private final ExecutorService templateWorkers=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"Seedfinder template scan");t.setDaemon(true);return t;});
 private final Set<Long> pendingScans=ConcurrentHashMap.newKeySet();
 private final ConcurrentLinkedQueue<ScanResult> scanResults=new ConcurrentLinkedQueue<>();
 private record ScanResult(int epoch,long key,int cx,int cz,String dim,List<TemplateScanner.Found> found,boolean success){}
 private int scanEpoch;
 private final int[] endHeights=new int[10];
 private int lastStructureCount=-1,lastValidationBiomes=-1,lastValidationSamples=-1,lastValidationStructures=-1,lastRefineCount=-1;
 private long lastValidationHash=Long.MIN_VALUE;
 private final Map<Long,Integer> owRegions=new HashMap<>();
 private final Map<StructureSearch.Observation,int[]> confirmedMarkers=new LinkedHashMap<>();
 private boolean highlightEvidence;

 @Override public void onInitializeClient(){
  version=FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
  official=version.startsWith("26.");
  model=StructureSearch.version(version);
  for(int r=0;r<=16;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
    if(Math.max(Math.abs(x),Math.abs(z))==r)offsets.add(new int[]{x,z});
  try {
   if(!official)mappings=FabricLoader.getInstance().getMappingResolver();
   bindGame();
   bindTick();
   try{bindLandmarks();}catch(Throwable ex){LOG.log(System.Logger.Level.WARNING,"Basic landmarks unavailable: "+ex);}
   try{if(sections!=null&&sectionContains!=null&&sectionBlock!=null){templates=new TemplateScanner(model);LOG.log(System.Logger.Level.INFO,"Loaded "+templates.templates+" local templates, "+templates.index.size()+" signatures, "+templates.families);}}catch(Throwable ex){LOG.log(System.Logger.Level.WARNING,"Template detector unavailable: "+ex);}
   try{bindHash();}catch(Throwable ex){LOG.log(System.Logger.Level.INFO,"Seed hash unavailable on this version.");}
   try{bindWaypoint();}catch(Throwable ex){LOG.log(System.Logger.Level.WARNING,"Waypoint binding: "+ex);}
   try{bindGizmos();}catch(Throwable ex){LOG.log(System.Logger.Level.INFO,"Using outlined light points on this version.");}
   register(localCommands);
   instance=this;
   LOG.log(System.Logger.Level.INFO,"SeedFinder portable adapter ready on "+version);
  }catch(Throwable e){disabled=true;LOG.log(System.Logger.Level.ERROR,"SeedFinder adapter unavailable: "+e,e);}
 }
 private Class<?> game(String officialName,String intermediary)throws Exception{
  return Class.forName(official?officialName:mappings.mapClassName("intermediary",intermediary));
 }
 private String method(String officialName,String owner,String name,String desc){
  return official?officialName:mappings.mapMethodName("intermediary",owner,name,desc);
 }
 private String field(String officialName,String owner,String name,String desc){
  return official?officialName:mappings.mapFieldName("intermediary",owner,name,desc);
 }
 private static Method firstMethod(Class<?> cls,String... names)throws Exception{
  for(String n:names)try{return cls.getMethod(n);}catch(NoSuchMethodException ignored){}
  throw new NoSuchMethodException(cls+" "+Arrays.toString(names));
 }
 private void bindGame()throws Exception{
  Class<?> w=game("net.minecraft.world.level.Level","net.minecraft.class_1937"),
    k=game("net.minecraft.resources.ResourceKey","net.minecraft.class_5321"),
    c=game("net.minecraft.world.level.chunk.ChunkAccess","net.minecraft.class_2791"),
    p=game("net.minecraft.world.level.ChunkPos","net.minecraft.class_1923"),
    b=game("net.minecraft.core.BlockPos","net.minecraft.class_2338"),
    blockOwner=game("net.minecraft.world.level.block.Blocks","net.minecraft.class_2246"),
    blockState=game("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase","net.minecraft.class_4970$class_4971");
  worldKey=w.getMethod(method("dimension","net.minecraft.class_1937","method_27983","()Lnet/minecraft/class_5321;"));
  keyId=official?firstMethod(k,"identifier","location"):k.getMethod(method("","net.minecraft.class_5321","method_29177","()Lnet/minecraft/class_2960;"));
  chunkPos=c.getMethod(method("getPos","net.minecraft.class_2791","method_12004","()Lnet/minecraft/class_1923;"));
  chunkMinY=c.getMethod(method("getMinY","net.minecraft.class_5539","method_31607","()I"));
  if(official){
   try{chunkX=p.getMethod("x");chunkZ=p.getMethod("z");}catch(NoSuchMethodException e){fieldX=p.getField("x");fieldZ=p.getField("z");}
  }else{
   fieldX=p.getField(field("x","net.minecraft.class_1923","field_9181","I"));
   fieldZ=p.getField(field("z","net.minecraft.class_1923","field_9180","I"));
  }
  blockPos=b.getConstructor(int.class,int.class,int.class);
  getBlockState=c.getMethod(method("getBlockState","net.minecraft.class_1922","method_8320","(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2680;"),b);
  stateBlock=blockState.getMethod(method("getBlock","net.minecraft.class_4970$class_4971","method_26204","()Lnet/minecraft/class_2248;"));
  bedrock=blockOwner.getField(field("BEDROCK","net.minecraft.class_2246","field_9987","Lnet/minecraft/class_2248;")).get(null);
  obsidian=blockOwner.getField(field("OBSIDIAN","net.minecraft.class_2246","field_10540","Lnet/minecraft/class_2248;")).get(null);
  Class<?> t=game("net.minecraft.network.chat.Component","net.minecraft.class_2561");
  try{textLiteral=t.getMethod(method("literal","net.minecraft.class_2561","method_43470","(Ljava/lang/String;)Lnet/minecraft/class_5250;"),String.class);}
  catch(NoSuchMethodException e){legacyText=game("net.minecraft.network.chat.Component","net.minecraft.class_2585").getConstructor(String.class);}
 }
 private void bindTick()throws Exception{
  Class<?> mc=game("net.minecraft.client.Minecraft","net.minecraft.class_310"),
    world=game("net.minecraft.client.multiplayer.ClientLevel","net.minecraft.class_638"),
    cache=game("net.minecraft.client.multiplayer.ClientChunkCache","net.minecraft.class_631"),
    status=game("net.minecraft.world.level.chunk.status.ChunkStatus","net.minecraft.class_2806"),
    player=game("net.minecraft.client.player.LocalPlayer","net.minecraft.class_746"),
    text=game("net.minecraft.network.chat.Component","net.minecraft.class_2561"),
    chunk=game("net.minecraft.world.level.chunk.ChunkAccess","net.minecraft.class_2791");
  clientWorld=mc.getField(field("level","net.minecraft.class_310","field_1687","Lnet/minecraft/class_638;"));
  clientPlayer=mc.getField(field("player","net.minecraft.class_310","field_1724","Lnet/minecraft/class_746;"));
  connection=mc.getMethod(method("getConnection","net.minecraft.class_310","method_1562","()Lnet/minecraft/class_634;"));
  chunkManager=world.getMethod(method("getChunkSource","net.minecraft.class_638","method_2935","()Lnet/minecraft/class_631;"));
  loadedChunk=cache.getMethod(method("getChunk","net.minecraft.class_631","method_2857","(IILnet/minecraft/class_2806;Z)Lnet/minecraft/class_2818;"),int.class,int.class,status,boolean.class);
  fullStatus=status.getField(field("FULL","net.minecraft.class_2806","field_12803","Lnet/minecraft/class_2806;")).get(null);
  playerX=player.getMethod(method("getX","net.minecraft.class_1297","method_23317","()D"));
  playerZ=player.getMethod(method("getZ","net.minecraft.class_1297","method_23321","()D"));
  if(official){
   systemMessage=player.getMethod("sendSystemMessage",text);
   overlayMessage=player.getMethod("sendOverlayMessage",text);
  }else{
   systemMessage=player.getMethod(method("","net.minecraft.class_1657","method_7353","(Lnet/minecraft/class_2561;Z)V"),text,boolean.class);
   overlayMessage=systemMessage;
  }
  try{oldNoise=chunk.getMethod(method("isOldNoiseGeneration","net.minecraft.class_2791","method_39297","()Z"));}catch(ReflectiveOperationException ignored){}
  // Temple finder is optional; manual marking remains available if block naming changes.
  try{
   Class<?> blocks=game("net.minecraft.world.level.block.Blocks","net.minecraft.class_2246");
   if(official){
    try{blue=blocks.getField("BLUE_TERRACOTTA").get(null);orange=blocks.getField("ORANGE_TERRACOTTA").get(null);}
    catch(NoSuchFieldException e){
     Object colors=blocks.getField("DYED_TERRACOTTA").get(null);
     blue=colors.getClass().getMethod("blue").invoke(colors);orange=colors.getClass().getMethod("orange").invoke(colors);
    }
   }else{
    blue=blocks.getField(field("","net.minecraft.class_2246","field_10409","Lnet/minecraft/class_2248;")).get(null);
    orange=blocks.getField(field("","net.minecraft.class_2246","field_10184","Lnet/minecraft/class_2248;")).get(null);
   }
  }catch(ReflectiveOperationException e){LOG.log(System.Logger.Level.INFO,"Automatic temple finder unavailable: "+e);}
 }
 private Object namedBlock(String name,String mapped)throws Exception {
  return game("net.minecraft.world.level.block.Blocks","net.minecraft.class_2246").getField(field(name,"net.minecraft.class_2246",mapped,"Lnet/minecraft/class_2248;")).get(null);
 }
 private void bindLandmarks()throws Exception{
  Class<?> chunk=game("net.minecraft.world.level.chunk.ChunkAccess","net.minecraft.class_2791");
  Class<?> sec=game("net.minecraft.world.level.chunk.LevelChunkSection","net.minecraft.class_2826");
  sections=chunk.getMethod(method("getSections","net.minecraft.class_2791","method_12006","()[Lnet/minecraft/class_2826;"));
  sectionContains=sec.getMethod(method("maybeHas","net.minecraft.class_2826","method_19523","(Ljava/util/function/Predicate;)Z"),java.util.function.Predicate.class);
  sectionBlock=sec.getMethod(method("getBlockState","net.minecraft.class_2826","method_12254","(III)Lnet/minecraft/class_2680;"),int.class,int.class,int.class);
  portal=namedBlock("NETHER_PORTAL","field_10316");
  hook=namedBlock("TRIPWIRE_HOOK","field_10348");wire=namedBlock("TRIPWIRE","field_10589");
  redstone=namedBlock("REDSTONE_WIRE","field_10091");stairs=namedBlock("COBBLESTONE_STAIRS","field_10596");
  table=namedBlock("CRAFTING_TABLE","field_9980");cauldron=namedBlock("CAULDRON","field_10593");
  planks=namedBlock("SPRUCE_PLANKS","field_9975");log=namedBlock("OAK_LOG","field_10431");
  landmarks=true;
  try{treasureChest=namedBlock("CHEST","field_10034");}catch(Exception ignored){}
  try{prismarineBricks=namedBlock("PRISMARINE_BRICKS","field_10006");}catch(Exception ignored){}
 }
 private void bindHash()throws Exception{
  Class<?> world=game("net.minecraft.world.level.Level","net.minecraft.class_1937");
  Class<?> source=game("net.minecraft.world.level.biome.BiomeManager","net.minecraft.class_4543");
  biomeManager=world.getMethod(method("getBiomeManager","net.minecraft.class_4538","method_22385","()Lnet/minecraft/class_4543;"));
  zoomSeed=source.getDeclaredField(field("biomeZoomSeed","net.minecraft.class_4543","field_20641","J"));
  zoomSeed.setAccessible(true);
  try{
   biomeAt=source.getMethod(method("getBiome","net.minecraft.class_4543","method_22393","(Lnet/minecraft/class_2338;)Lnet/minecraft/class_6880;"),blockPos.getDeclaringClass());
   Class<?> holder=game("net.minecraft.core.Holder","net.minecraft.class_6880");
   biomeKey=holder.getMethod(method("unwrapKey","net.minecraft.class_6880","method_40230","()Ljava/util/Optional;"));
  }catch(Exception ignored){}
 }
 private void captureHash(Object w){
  if(biomeManager==null||zoomSeed==null)return;
  try{long hash=zoomSeed.getLong(biomeManager.invoke(w));if(hash!=0)session.hash=hash;}catch(Throwable ex){biomeManager=null;LOG.log(System.Logger.Level.DEBUG,"Seed hash unavailable: "+ex);}
 }
 private String biomeName(Object world,int x,int y,int z){
  if(biomeAt==null||biomeKey==null||biomeManager==null)return "";
  try{Object holder=biomeAt.invoke(biomeManager.invoke(world),blockPos.newInstance(x,y,z));Optional<?> key=(Optional<?>)biomeKey.invoke(holder);return key.isPresent()?keyId.invoke(key.get()).toString():"";}catch(Exception ignored){return "";}
 }
 private String nameAt(Object chunk,int x,int y,int z)throws Exception{return TemplateScanner.blockName(block(chunk,x,y,z));}
 private static final Set<String> TREASURE_BASE=Set.of("sandstone","stone","andesite","granite","diorite","coal_ore","iron_ore","gold_ore","gravel");
 private static final Set<String> TREASURE_COVER=Set.of("sand","sandstone","gravel","stone","andesite","granite","diorite","snow_block");
 private void detectTreasure(Object world,Object chunk,int cx,int cz)throws Exception{
  if(treasureChest==null)return;
  boolean chest=false;for(Object sec:(Object[])sections.invoke(chunk))if(contains(sec,treasureChest)){chest=true;break;}if(!chest)return;
  int x=(cx<<4)+9,z=(cz<<4)+9;
  for(int y=-32;y<=90;y++){
   if(block(chunk,x,y,z)!=treasureChest)continue;
   String biome=biomeName(world,x,64,z);
   if(!biome.equals("minecraft:beach")&&!biome.equals("minecraft:snowy_beach"))continue;
   if(!TREASURE_BASE.contains(nameAt(chunk,x,y-1,z))||!TREASURE_COVER.contains(nameAt(chunk,x,y+1,z)))continue;
   int natural=0;for(int[] d:new int[][]{{1,0},{0,1},{-1,0},{0,-1}})if(TREASURE_COVER.contains(nameAt(chunk,x+d[0],y,z+d[1])))natural++;
   if(natural>=3){recordLandmark("buried_treasure",cx,cz,y);return;}
  }
 }
 private void detectMonument(Object world,Map<Long,Object> nearby,int cx,int cz)throws Exception{
  if(prismarineBricks==null)return;Object chunk=nearby.get(chunkKey(cx,cz));if(chunk==null)return;
  boolean has=false;for(Object sec:(Object[])sections.invoke(chunk))if(contains(sec,prismarineBricks)){has=true;break;}if(!has)return;
  // Match the central outer roof (not arbitrary prismarine rooms).
  int bx=cx<<4,bz=cz<<4;
  for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++){
   int x=bx+dx,z=bz+dz;if(block(chunk,x,56,z)!=prismarineBricks)continue;
   if(!matchMonument(nearby,x,z))continue;
   int sx=cx+1,sz=cz+1;
   if(biomeName(world,(sx<<4)+8,64,(sz<<4)+8).contains("ocean"))recordLandmark("monument",sx,sz,56);
  }
 }
 private String nearbyName(Map<Long,Object> nearby,int x,int y,int z)throws Exception{
  Object c=nearby.get(chunkKey(x>>4,z>>4));return c==null?"":nameAt(c,x,y,z);
 }
 private boolean matchMonument(Map<Long,Object> chunks,int x,int z)throws Exception{
  for(int i=0;i<4;i++){
   int dx=i>=2?7:0,dz=i%2==0?0:7;
   for(int y=56;y<59;y++)if(!nearbyName(chunks,x+dx,y,z+dz).equals("prismarine_bricks"))return false;
   if(!nearbyName(chunks,x+(i>=2?6:1),59,z+(i%2==0?1:6)).equals("prismarine_bricks"))return false;
   int xx=x+(i>=2?5:2),zz=z+(i%2==0?2:5);
   if(!nearbyName(chunks,xx,60,zz).equals("prismarine_bricks")||!nearbyName(chunks,xx,59,zz).equals("sea_lantern"))return false;
  }
  for(int dx=2;dx<=5;dx++)for(int dz=2;dz<=5;dz++)if(((dx==2||dx==5)^(dz==2||dz==5))&&!nearbyName(chunks,x+dx,60,z+dz).equals("prismarine"))return false;
  return true;
 }
 private void bindWaypoint()throws Exception{
  Class<?> player=game("net.minecraft.client.player.LocalPlayer","net.minecraft.class_746");
  playerY=player.getMethod(method("getY","net.minecraft.class_1297","method_23318","()D"));
  try{playerYaw=player.getMethod(method("getYRot","net.minecraft.class_1297","method_36454","()F"));}catch(Exception ignored){}
  Class<?> h=game("net.minecraft.world.level.levelgen.Heightmap$Types","net.minecraft.class_2902$class_2903");
  Class<?> chunk=game("net.minecraft.world.level.chunk.ChunkAccess","net.minecraft.class_2791");
  try{heightAt=chunk.getMethod(method("getHeight","net.minecraft.class_2791","method_12005","(Lnet/minecraft/class_2902$class_2903;II)I"),h,int.class,int.class);
   surfaceHeight=h.getField(field("MOTION_BLOCKING_NO_LEAVES","net.minecraft.class_2902$class_2903","field_13203","Lnet/minecraft/class_2902$class_2903;")).get(null);
  }catch(Exception ignored){}
  Class<?> pt=game("net.minecraft.core.particles.ParticleTypes","net.minecraft.class_2398");
  outlineParticle=pt.getField(field("END_ROD","net.minecraft.class_2398","field_11207","Lnet/minecraft/class_2400;")).get(null);
  Class<?> w=game("net.minecraft.client.multiplayer.ClientLevel","net.minecraft.class_638"), opt=game("net.minecraft.core.particles.ParticleOptions","net.minecraft.class_2394");
  try{particle=w.getMethod(method("addParticle","net.minecraft.class_638","method_8466","(Lnet/minecraft/class_2394;ZZDDDDDD)V"),opt,boolean.class,boolean.class,double.class,double.class,double.class,double.class,double.class,double.class);}
  catch(NoSuchMethodException e){particle=w.getMethod(method("addParticle","net.minecraft.class_1937","method_8466","(Lnet/minecraft/class_2394;ZDDDDDD)V"),opt,boolean.class,double.class,double.class,double.class,double.class,double.class,double.class);}
 }
 private void bindGizmos()throws Exception{
  Class<?> mc=game("net.minecraft.client.Minecraft","net.minecraft.class_310");
  Class<?> drawing=game("net.minecraft.gizmos.Gizmos","net.minecraft.class_12180");
  Class<?> style=game("net.minecraft.gizmos.GizmoStyle","net.minecraft.class_12179");
  Class<?> props=game("net.minecraft.gizmos.GizmoProperties","net.minecraft.class_12178");
  Class<?> box=game("net.minecraft.world.phys.AABB","net.minecraft.class_238");
  gizmoScope=mc.getMethod(method("collectPerTickGizmos","net.minecraft.class_310","method_75308","()Lnet/minecraft/class_12180$class_12181;"));
  gizmoBox=drawing.getMethod(method("cuboid","net.minecraft.class_12180","method_75541","(Lnet/minecraft/class_238;Lnet/minecraft/class_12179;)Lnet/minecraft/class_12178;"),box,style);
  gizmoStyle=style.getMethod(method("strokeAndFill","net.minecraft.class_12179","method_75537","(IFI)Lnet/minecraft/class_12179;"),int.class,float.class,int.class);
  gizmoTop=props.getMethod(method("setAlwaysOnTop","net.minecraft.class_12178","method_75533","()Lnet/minecraft/class_12178;"));
  aabb=box.getConstructor(double.class,double.class,double.class,double.class,double.class,double.class);
  gizmos=true;
 }
 private void drawBox(double x1,double y1,double z1,double x2,double y2,double z2,int color,int fill,boolean throughTerrain)throws Exception{
  Object box=aabb.newInstance(x1,y1,z1,x2,y2,z2);
  Object style=gizmoStyle.invoke(null,color,2.5f,fill);
  Object prop=gizmoBox.invoke(null,box,style);
  if(throughTerrain)gizmoTop.invoke(prop);
 }
 private void paintHighlight(Object mc){
  if(!guide||highlight==null||disabled)return;
  int[] h=highlight;int x=h[0],y=h[1],z=h[2];
  double radius=highlightEvidence?7.5:highlightPortal?1.5:3.0;
  int color=highlightEvidence?0xff58f58d:highlightPortal?0xffffc42d:0xff25e7ff;
  if(gizmos){
   try(AutoCloseable scope=(AutoCloseable)gizmoScope.invoke(mc)){
    drawBox(x+.5-radius,y+.02,z+.5-radius,x+.5+radius,y+.18,z+.5+radius,color,highlightEvidence?0x3058f58d:highlightPortal?0x35ffc42d:0x3525e7ff,false);
    drawBox(x+.5-radius,y,z+.5-radius,x+.5+radius,y+(highlightEvidence?12:3),z+.5+radius,color,0,highlightEvidence);
    drawBox(x+.15,y,z+.15,x+.85,y+14,z+.85,color,0,true);
    return;
   }catch(Throwable e){gizmos=false;LOG.log(System.Logger.Level.WARNING,"Native outline unavailable: "+e);}
  }
  if(particle==null||ticks%10!=0)return;
  try{
   Object w=clientWorld.get(mc);if(w==null)return;
   // Older releases: non-flame light points tracing the single destination box.
   for(int i=0;i<=6;i++){double a=-radius+2*radius*i/6;
    for(int level=0;level<=1;level++){double yy=y+.12+level*3;
     point(w,x+.5+a,yy,z+.5-radius);point(w,x+.5+a,yy,z+.5+radius);
     point(w,x+.5-radius,yy,z+.5+a);point(w,x+.5+radius,yy,z+.5+a);
    }
   }
   for(int i=0;i<8;i++)point(w,x+.5,y+i*1.5,z+.5);
  }catch(Throwable e){LOG.log(System.Logger.Level.DEBUG,"Outline skipped: "+e);}
 }
 private void point(Object w,double x,double y,double z)throws Exception{
  if(particle.getParameterCount()==9)particle.invoke(w,outlineParticle,true,false,x,y,z,0d,0d,0d);
  else particle.invoke(w,outlineParticle,true,x,y,z,0d,0d,0d);
 }
 private boolean contains(Object sec,Object expected)throws Exception{
  return (boolean)sectionContains.invoke(sec,(java.util.function.Predicate<Object>)state->{try{return stateBlock.invoke(state)==expected;}catch(Exception e){return false;}});
 }
 private void scanPortal(Object chunk,int cx,int cz,int min)throws Exception{
  if(!landmarks||!portalScans.add(cx+","+cz))return;
  Object[] ss=(Object[])sections.invoke(chunk);
  for(int i=0;i<ss.length;i++){Object sec=ss[i];if(!contains(sec,portal))continue;
   for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)
    if(stateBlock.invoke(sectionBlock.invoke(sec,x,y,z))==portal){portals.add(new int[]{(cx<<4)+x,min+i*16+y,(cz<<4)+z});return;}
  }
 }
 private static long chunkKey(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 private String portalWaypoint(Object w,Object p)throws Exception{
  if(portals.isEmpty())return "Find a Nether portal";
  double x=(double)playerX.invoke(p),z=(double)playerZ.invoke(p);
  int[] best=null;double dist=Double.MAX_VALUE;
  Object manager=chunkManager.invoke(w);
  for(int[] pos:portals){
   Object c=loadedChunk.invoke(manager,pos[0]>>4,pos[2]>>4,fullStatus,false);
   if(c==null||block(c,pos[0],pos[1],pos[2])!=portal)continue;
   double d=Math.hypot(pos[0]-x,pos[2]-z);if(d<dist){best=pos;dist=d;}
  }
  if(best==null||dist>160)return "Find a Nether portal";
  highlight=best.clone();highlightPortal=true;
  return "Gold portal • "+(int)dist+"m";
 }
 private String exploration(Object w,Object p,String label)throws Exception{
  double x=(double)playerX.invoke(p),z=(double)playerZ.invoke(p);
  int pcx=(int)Math.floor(x)>>4,pcz=(int)Math.floor(z)>>4;
  boolean ow=keyId.invoke(worldKey.invoke(w)).toString().equals("minecraft:overworld");
  Object manager=chunkManager.invoke(w);
  if(surveyTarget!=null){
   double dist=Math.hypot(surveyTarget[0]-x,surveyTarget[2]-z);
   if(dist<9||walked.contains(chunkKey(surveyTarget[0]>>4,surveyTarget[2]>>4))){
    reached.add(chunkKey(surveyTarget[0]>>4,surveyTarget[2]>>4));surveyTarget=null;
   }else if(dist>160||loadedChunk.invoke(manager,surveyTarget[0]>>4,surveyTarget[2]>>4,fullStatus,false)==null)surveyTarget=null;
  }
  if(surveyTarget==null){
   double yaw=playerYaw==null?0:Math.toRadians(((Number)playerYaw.invoke(p)).doubleValue());
   double fx=-Math.sin(yaw),fz=Math.cos(yaw),bestScore=Double.MAX_VALUE;
   for(int[] offset:offsets){
    int r=Math.max(Math.abs(offset[0]),Math.abs(offset[1]));if(r<2||r>8)continue;
    int cx=pcx+offset[0],cz=pcz+offset[1];long key=chunkKey(cx,cz);
    if(walked.contains(key)||reached.contains(key))continue;
    Object c=loadedChunk.invoke(manager,cx,cz,fullStatus,false);if(c==null)continue;
    int bx=(cx<<4)+8,bz=(cz<<4)+8;
    double distance=Math.hypot(bx-x,bz-z),forward=((bx-x)*fx+(bz-z)*fz)/Math.max(1,distance);
    double score=Math.abs(distance-96)-forward*32;
    int y=(int)Math.floor((double)playerY.invoke(p));
    if(ow&&heightAt!=null&&surfaceHeight!=null)y=(int)heightAt.invoke(c,surfaceHeight,8,8)+1;
    if(score<bestScore){bestScore=score;surveyTarget=new int[]{bx,y,bz};}
   }
  }
  if(surveyTarget==null)return label+" | Explore farther";
  highlight=surveyTarget.clone();highlightPortal=false;
  double dist=Math.hypot(surveyTarget[0]-x,surveyTarget[2]-z);
  String[] dirs={"E","SE","S","SW","W","NW","N","NE"};
  int direction=Math.floorMod((int)Math.round(Math.atan2(surveyTarget[2]-z,surveyTarget[0]-x)/(Math.PI/4)),8);
  return label+" | "+dirs[direction]+" "+(int)dist+"m";
 }
 private boolean signature(Object chunk,int cx,int cz,int y,int rot,int depth,int[][] points,Object[] blocks)throws Exception{
  for(int i=0;i<points.length;i++){int[] p=points[i];int x=rot<2?p[0]:rot==2?p[2]:depth-1-p[2];int z=rot==0?p[2]:rot==1?depth-1-p[2]:p[0];
   if(block(chunk,(cx<<4)+x,y+p[1],(cz<<4)+z)!=blocks[i])return false;
  }return true;
 }
 private void detectExtra(Object chunk,int cx,int cz)throws Exception{
  if(!landmarks)return;
  boolean jungle=false,hut=false;
  for(Object sec:(Object[])sections.invoke(chunk)){if(!jungle&&contains(sec,hook))jungle=true;if(!hut&&contains(sec,cauldron))hut=true;if(jungle&&hut)break;}
  if(!jungle&&!hut)return;
  for(int y=20;y<=200;y++)for(int r=0;r<4;r++){
   if(jungle&&signature(chunk,cx,cz,y,r,15,new int[][]{{1,-3,8},{4,-3,8},{2,-3,8},{3,-3,8},{5,-3,7},{5,-3,6},{5,9,6},{6,9,8}},new Object[]{hook,hook,wire,wire,redstone,redstone,stairs,stairs})){
    recordLandmark("jungle_temple",cx,cz,y);jungle=false;
   }
   if(hut&&signature(chunk,cx,cz,y,r,9,new int[][]{{4,2,6},{3,2,6},{1,1,1},{5,1,7},{1,0,2},{5,0,2}},new Object[]{cauldron,table,planks,planks,log,log})){
    recordLandmark("swamp_hut",cx,cz,y);hut=false;
   }
   if(!jungle&&!hut)return;
  }
 }
 private Object text(String message)throws Exception{return textLiteral!=null?textLiteral.invoke(null,message):legacyText.newInstance(message);}
 private void tell(String message,boolean hud){
  try{
   if(client==null)return;
   Object p=clientPlayer.get(client);if(p==null)return;
   Method m=hud?overlayMessage:systemMessage;Object t=themedText(message,ChatTheme.tone(message));
   if(official)m.invoke(p,t);else m.invoke(p,t,hud);
  }catch(Exception e){LOG.log(System.Logger.Level.INFO,message);}
 }
 private void reset(){Arrays.fill(endHeights,0);scanEpoch++;pendingScans.clear();scanResults.clear();confirmedMarkers.clear();owRegions.clear();lastStructureCount=lastValidationBiomes=lastValidationSamples=lastValidationStructures=lastRefineCount=-1;lastValidationHash=Long.MIN_VALUE;session.cancel.set(true);session=new Session();guide=false;attempted=false;announced=false;validating=false;previous="";structureScans.clear();portalScans.clear();portals.clear();previousWorld=null;surveyTarget=null;highlight=null;walked.clear();reached.clear();skippedOld.clear();observed.clear();cursor=0;}
 private void guideStart(boolean overworld){
  session.cancel.set(true);lastStructureCount=lastValidationBiomes=lastValidationSamples=lastValidationStructures=lastRefineCount=-1;lastValidationHash=Long.MIN_VALUE;guide=true;structuresOnly=overworld;attempted=false;announced=false;validating=false;previous="";cursor=0;ticks=0;surveyTarget=null;highlight=null;walked.clear();reached.clear();
 }
 public static void clientTick(Object mc){if(instance!=null){instance.tick(mc);instance.paintHighlight(mc);}}
 /** Expose the local tree for parsing and completion; execution stays in the local dispatcher. */
 @SuppressWarnings({"rawtypes","unchecked"})
 public static void advertiseSuggestionBox(Object box){
  if(box==null)return;
  try{
   Class<?> c=box.getClass();
   while(c!=null){
    try{Field f=c.getDeclaredField("dispatcher");f.setAccessible(true);advertiseCommands((CommandDispatcher<?>)f.get(box));return;}
    catch(NoSuchFieldException missing){c=c.getSuperclass();}
   }
  }catch(ReflectiveOperationException e){LOG.log(System.Logger.Level.WARNING,"Local command suggestions unavailable: "+e);}
 }
 public static void advertiseCommands(CommandDispatcher<?> target){
  PortableMod mod=instance;
  if(mod==null||target==null)return;
  var node=mod.localCommands.getRoot().getChild("seedfinder");
  if(node!=null&&target.getRoot().getChild("seedfinder")==null)
   ((com.mojang.brigadier.tree.RootCommandNode)target.getRoot()).addChild(node);
 }
 public static boolean handleCommand(String raw,boolean slashRequired){
  if(raw==null)return false;
  String cmd=raw.trim();
  if(slashRequired&&!cmd.startsWith("/"))return false;
  if(cmd.startsWith("/"))cmd=cmd.substring(1);
  if(!(cmd.equals("seedfinder")||cmd.startsWith("seedfinder ")))return false;
  PortableMod mod=instance;
  if(mod==null){LOG.log(System.Logger.Level.WARNING,"SeedFinder command unavailable; see latest.log");return true;}
  try{mod.localCommands.execute(cmd,mod);}catch(Exception e){mod.tell("SeedFinder: "+e.getMessage(),false);}
  return true;
 }
 private void tick(Object mc){
  client=mc;if(disabled)return;
  try{
   Object connected=connection.invoke(mc);
   if(lastConnection!=connected){reset();lastConnection=connected;}
   Object w=clientWorld.get(mc),p=clientPlayer.get(mc);if(w==null||p==null){highlight=null;return;}
   if(w!=previousWorld){scanEpoch++;pendingScans.clear();scanResults.clear();previousWorld=w;portalScans.clear();portals.clear();surveyTarget=null;highlight=null;walked.clear();reached.clear();cursor=0;centerX=Integer.MIN_VALUE;}
   String dim=keyId.invoke(worldKey.invoke(w)).toString();
   boolean ow=dim.equals("minecraft:overworld"),nether=dim.equals("minecraft:the_nether");
   if(guide&&dim.equals("minecraft:the_end")&&ticks%10==0)scanEndPillars(w);
   if(ow&&(guide||session.hash==0))captureHash(w);drainScans();
   int cx=(int)Math.floor((double)playerX.invoke(p))>>4,cz=(int)Math.floor((double)playerZ.invoke(p))>>4;
   walked.add(chunkKey(cx,cz));
   if(centerX==Integer.MIN_VALUE||Math.abs(cx-centerX)>2||Math.abs(cz-centerZ)>2){centerX=cx;centerZ=cz;cursor=0;}
   Object manager=chunkManager.invoke(w);
   surveyWork=0;
   for(int i=0;i<(guide&&structuresOnly?12:4);i++){
    int[] o=offsets.get(cursor++%(guide&&structuresOnly?offsets.size():289));
    Object c=loadedChunk.invoke(manager,centerX+o[0],centerZ+o[1],fullStatus,false);
    if(c!=null)onChunk(w,c);
   }
   if(!guide)return;
   var s=session;
   if(++ticks%10!=0)return;
   highlight=null;highlightEvidence=false;
   String task;
   if(s.running.get())task=s.state.equals("Searching structures")?"Searching structures "+s.progress.get()+"%":(s.state.equals("CPU")||s.state.startsWith("CPU (")||s.state.equals("GPU"))?s.state+" "+Math.min(100,(int)(s.progress.get()*100.0/PREFIX_COUNT))+"%":s.state;
   else if(s.worlds.size()==1){
    long seed=s.worlds.iterator().next();tell("Seed found: "+seed,false);tell("Seed found! See chat",true);guide=false;return;
   }else if(!s.structures.isEmpty()){
    if(structuresOnly&&observed.size()!=lastRefineCount){
     lastRefineCount=observed.size();s.refine(List.copyOf(observed),model);task="Checking new structures";
    }else if(s.canLift()&&s.structures.size()<=4096&&
      ((s.generation.snapshot().count()+s.generation.snapshot().featureCount())!=lastValidationBiomes||s.count(Layer.OVERWORLD)!=lastValidationSamples||s.structures.size()!=lastValidationStructures||s.hash!=lastValidationHash)){
     lastValidationBiomes=s.generation.snapshot().count()+s.generation.snapshot().featureCount();lastValidationSamples=s.count(Layer.OVERWORLD);lastValidationStructures=s.structures.size();lastValidationHash=s.hash;
     s.liftAll();task="Checking full seed";
    }else if(!ow)task=dim.equals("minecraft:the_end")?"End pillars: "+pillarProgress()+"/10 | Return when ready":"Return to Overworld";
    else task=exploration(w,p,(s.worlds.isEmpty()?s.structures.size()+" lower candidates":s.worlds.size()+" full candidates")+" | Need more evidence");
   }else if(structuresOnly){
    if(!ow)task=dim.equals("minecraft:the_end")?"End pillars: "+pillarProgress()+"/10 | Return when ready":"Return to Overworld";
    else if(observed.size()!=lastStructureCount&&StructureSearch.bits(observed,model)>=50&&observed.size()>=5){
     lastStructureCount=observed.size();s.startStructures(List.copyOf(observed),model);task="Searching structures...";
    }else {
     task=exploration(w,p,structureScans.isEmpty()&&!skippedOld.isEmpty()?"Old terrain: explore farther":"Scanned "+structureScans.size()+" | Found "+observed.size());
     if(!s.state.equals("idle")&&s.state.contains("evidence"))task="Found "+observed.size()+" | "+s.state;
    }
   }else if(!attempted&&s.ready()){
    attempted=true;s.start("auto");task="Searching...";
   }else if(attempted){
    structuresOnly=true;task="Try Overworld structures";
   }else if(ow)task=portalWaypoint(w,p);
   else if(nether)task=ticks<80?"Scanning Nether...":exploration(w,p,"Explore nearby");
   else task="Return to Overworld";
   if(!task.equals(previous)&&!task.startsWith("Old terrain")&&!task.startsWith("Searching")&&!task.startsWith("Scanned")&&!task.startsWith("Portal:")&&!task.startsWith("Explore nearby"))tell(task,false);
   if(ow&&structuresOnly&&!s.running.get())showNearestEvidence(p);
   previous=task;tell(task,true);
  }catch(Throwable e){guide=false;LOG.log(System.Logger.Level.ERROR,"Guide stopped: "+e,e);tell("Guide unavailable. See latest.log.",false);}
 }
 private int pillarProgress(){int n=0;for(int h:endHeights)if(h!=0)n++;return n;}
 private void scanEndPillars(Object world)throws Exception{
  Session s=session;if(s.extra.pillarCount()>0||s.running.get())return;
  Object manager=chunkManager.invoke(world);
  for(int i=0;i<10;i++){
   if(endHeights[i]!=0)continue;
   int[] p=SupplementalEvidence.center(i,false);
   Object chunk=loadedChunk.invoke(manager,p[0]>>4,p[1]>>4,fullStatus,false);
   if(chunk==null)continue;
   for(int h=76;h<=103;h+=3)if(block(chunk,p[0],h,p[1])==bedrock&&block(chunk,p[0],h-1,p[1])==obsidian){endHeights[i]=h;break;}
  }
  if(pillarProgress()==10){
   if(s.extra.setPillars(endHeights)){s.evidenceChanged();lastStructureCount=-1;tell("All 10 End pillars recorded. Extra seed constraints active.",false);}
   else{Arrays.fill(endHeights,0);tell("End pillars do not match original vanilla heights.",false);}
  }
 }
 private Object block(Object chunk,int x,int y,int z)throws Exception{
  return stateBlock.invoke(getBlockState.invoke(chunk,blockPos.newInstance(x,y,z)));
 }
 private void detectTemple(Object chunk,int cx,int cz)throws Exception{
  if(blue==null||orange==null)return;
  if(landmarks){
   boolean hasBlue=false;
   for(Object sec:(Object[])sections.invoke(chunk))if(contains(sec,blue)){hasBlue=true;break;}
   if(!hasBlue)return;
  }
  int x=(cx<<4)+10,z=(cz<<4)+10;
  for(int y=20;y<=200;y++){
   if(block(chunk,x,y,z)!=blue)continue;
   boolean match=true;
   for(int[] d:new int[][]{{2,0},{-2,0},{0,2},{0,-2},{1,1},{1,-1},{-1,1},{-1,-1}})
    if(block(chunk,x+d[0],y,z+d[1])!=orange){match=false;break;}
   if(match){recordLandmark("desert_temple",cx,cz,y);break;}
  }
 }
 private void recordLandmark(String type,int cx,int cz,int y){var o=new StructureSearch.Observation(type,cx,cz);if(observe(o)||observed.contains(o))confirmedMarkers.put(o,new int[]{(cx<<4)+8,y,(cz<<4)+8});}
 private boolean observe(StructureSearch.Observation o){
  var rule=StructureSearch.rule(o,model);
  if(rule==null||!rule.valid())return false;
  if(observed.add(o)){attempted=false;tell(o.type().replace('_',' ')+" found ("+observed.size()+")",false);return true;}
  return false;
 }
 private void showNearestEvidence(Object player)throws Exception{
  double px=(double)playerX.invoke(player),pz=(double)playerZ.invoke(player);double best=80;
  for(var entry:confirmedMarkers.entrySet()){
   if(Set.of("end_city","bastion","fortress","nether_fossil").contains(entry.getKey().type()))continue;
   int[] mark=entry.getValue();
   double d=Math.hypot(mark[0]-px,mark[2]-pz);
   if(d<best){best=d;highlight=mark;highlightPortal=false;highlightEvidence=true;}
  }
 }
 private void drainScans(){
  for(ScanResult r;(r=scanResults.poll())!=null;){
   if(r.epoch!=scanEpoch)continue;
   pendingScans.remove(r.key);
   if(!r.success)continue;
   structureScans.add(r.dim+":"+r.cx+","+r.cz);
   for(var hit:r.found){
    var o=hit.observation();
    boolean end=r.dim.equals("minecraft:the_end"),nether=r.dim.equals("minecraft:the_nether");
    boolean netherType=Set.of("bastion","fortress","nether_fossil").contains(o.type());
    if(end!=o.type().equals("end_city")||nether&&!netherType&&!o.type().equals("ruined_portal")||!nether&&netherType)continue;
    if(observe(o)||observed.contains(o))confirmedMarkers.put(o,new int[]{(o.x()<<4)+8,hit.y(),(o.z()<<4)+8});
   }
  }
 }
 private void scheduleScan(Object world,Object chunk,int cx,int cz,int min,String dim)throws Exception{
  long key=chunkKey(cx,cz);
  if(pendingScans.size()>=24||pendingScans.contains(key))return;
  if(templates==null||templates.templates==0){
   if(dim.equals("minecraft:overworld")){detectExtra(chunk,cx,cz);detectTemple(chunk,cx,cz);}structureScans.add(dim+":"+cx+","+cz);return;
  }
  // Capture only nearby chunks already resident in the client; never load them from the server.
  Object manager=chunkManager.invoke(world);Map<Long,Object> nearby=new HashMap<>();
  for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
   Object n=loadedChunk.invoke(manager,cx+dx,cz+dz,fullStatus,false);
   if(n==null&&Math.abs(dx)<=1&&Math.abs(dz)<=1)return;
   if(n!=null)nearby.put(chunkKey(cx+dx,cz+dz),n);
  }
  if(!pendingScans.add(key))return;
  int epoch=scanEpoch;
  try{if(dim.equals("minecraft:overworld")){detectExtra(chunk,cx,cz);detectTemple(chunk,cx,cz);detectTreasure(world,chunk,cx,cz);detectMonument(world,nearby,cx,cz);}}catch(Exception ex){LOG.log(System.Logger.Level.DEBUG,"Basic landmark scan skipped: "+ex);}
  templateWorkers.submit(()->{
   try{
    var found=templates.scan(cx,cz,new TemplateScanner.Access(){
     public Object[] sections()throws Exception{return (Object[])PortableMod.this.sections.invoke(chunk);}
     public int minY(){return min;}
     public boolean couldContain(Object sec)throws Exception{
      return (boolean)sectionContains.invoke(sec,(java.util.function.Predicate<Object>)state->{
       try{return templates.anchorGroups.contains(templates.blockGroup(stateBlock.invoke(state)));}catch(Exception ex){return false;}
      });
     }
     public String groupAt(Object sec,int x,int y,int z)throws Exception{return templates.blockGroup(stateBlock.invoke(sectionBlock.invoke(sec,x,y,z)));}
     public String groupAt(int x,int y,int z)throws Exception{
      Object c=nearby.get(chunkKey(x>>4,z>>4));return c==null?null:templates.blockGroup(block(c,x,y,z));
     }
    });
    scanResults.add(new ScanResult(epoch,key,cx,cz,dim,found,true));
   }catch(Throwable ex){LOG.log(System.Logger.Level.DEBUG,"Template scan skipped: "+ex);scanResults.add(new ScanResult(epoch,key,cx,cz,dim,List.of(),false));}
  });
 }
 private Method styleGet,styleColor,styleBold,styleSet;
 private Object themedText(String label,ChatTheme.Tone tone)throws Exception{
  Object t=text(label);
  try{
   if(styleSet==null){
    Class<?> style=game("net.minecraft.network.chat.Style","net.minecraft.class_2583");
    Class<?> component=game("net.minecraft.network.chat.Component","net.minecraft.class_2561");
    Class<?> mutable=game("net.minecraft.network.chat.MutableComponent","net.minecraft.class_5250");
    styleGet=component.getMethod(method("getStyle","net.minecraft.class_2561","method_10866","()Lnet/minecraft/class_2583;"));
    styleColor=style.getMethod(method("withColor","net.minecraft.class_2583","method_36139","(I)Lnet/minecraft/class_2583;"),int.class);
    styleBold=style.getMethod(method("withBold","net.minecraft.class_2583","method_10982","(Ljava/lang/Boolean;)Lnet/minecraft/class_2583;"),Boolean.class);
    styleSet=mutable.getMethod(method("setStyle","net.minecraft.class_5250","method_10862","(Lnet/minecraft/class_2583;)Lnet/minecraft/class_5250;"),style);
   }
   Object st=styleGet.invoke(t);
   st=styleColor.invoke(st,tone.rgb);
   st=styleBold.invoke(st,tone.bold);
   return styleSet.invoke(t,st);
  }catch(ReflectiveOperationException e){return t;}
 }
 private Object clickable(String label,String command)throws Exception{
  Object t=themedText(label,ChatTheme.choice(command));
  Class<?> click=game("net.minecraft.network.chat.ClickEvent","net.minecraft.class_2558"),
    style=game("net.minecraft.network.chat.Style","net.minecraft.class_2583"),
    text=game("net.minecraft.network.chat.Component","net.minecraft.class_2561"),
    mutable=game("net.minecraft.network.chat.MutableComponent","net.minecraft.class_5250");
  Object ev;
  try{ev=game("net.minecraft.network.chat.ClickEvent$RunCommand","net.minecraft.class_2558$class_10609").getConstructor(String.class).newInstance(command);}
  catch(ReflectiveOperationException e){
   Class<?> action=game("net.minecraft.network.chat.ClickEvent$Action","net.minecraft.class_2558$class_2559");
   Object run=action.getField(field("RUN_COMMAND","net.minecraft.class_2558$class_2559","field_11750","Lnet/minecraft/class_2558$class_2559;")).get(null);
   ev=click.getConstructor(action,String.class).newInstance(run,command);
  }
  Object st=text.getMethod(method("getStyle","net.minecraft.class_2561","method_10866","()Lnet/minecraft/class_2583;")).invoke(t);
  st=style.getMethod(method("withClickEvent","net.minecraft.class_2583","method_10958","(Lnet/minecraft/class_2558;)Lnet/minecraft/class_2583;"),click).invoke(st,ev);
  return mutable.getMethod(method("setStyle","net.minecraft.class_5250","method_10862","(Lnet/minecraft/class_2583;)Lnet/minecraft/class_5250;"),style).invoke(t,st);
 }
 private void choice(Object source,String label,String command){
  try{
   Object p=clientPlayer.get(client);Object t=clickable(label,command);
   if(official)systemMessage.invoke(p,t);else systemMessage.invoke(p,t,false);
  }catch(Throwable e){reply(source,label+" — "+command);}
 }
 private void reply(Object source,String message){tell(message,false);}
 private void register(CommandDispatcher<Object> dispatcher){
  var root=LiteralArgumentBuilder.<Object>literal("seedfinder");
  root.executes(c->{reply(c.getSource(),session.status());return 1;});
  var start=LiteralArgumentBuilder.<Object>literal("start").executes(c->{
   guide=false;session.cancel.set(true);
   reply(c.getSource(),RouteAdvice.QUESTION);
   choice(c.getSource(),RouteAdvice.NETHER,"/seedfinder start nether");
   choice(c.getSource(),RouteAdvice.OVERWORLD,"/seedfinder start overworld");
   reply(c.getSource(),RouteAdvice.NETHER_HINT);
   reply(c.getSource(),RouteAdvice.INPUT);
   return 1;
  });
  start.then(LiteralArgumentBuilder.<Object>literal("nether").executes(c->{guideStart(false);reply(c.getSource(),"Nether route selected.");return 1;}));
  start.then(LiteralArgumentBuilder.<Object>literal("overworld").executes(c->{guideStart(true);reply(c.getSource(),"Overworld selected. Explore new chunks; green outlines mark evidence.");return 1;}));
  root.then(start);
  root.then(LiteralArgumentBuilder.<Object>literal("nether").executes(c->{guideStart(false);reply(c.getSource(),"Nether route selected.");return 1;}));
  root.then(LiteralArgumentBuilder.<Object>literal("overworld").executes(c->{guideStart(true);reply(c.getSource(),"Overworld selected. Explore new chunks; green outlines mark evidence.");return 1;}));
  root.then(LiteralArgumentBuilder.<Object>literal("rescan").executes(c->{cursor=0;centerX=Integer.MIN_VALUE;scanEpoch++;pendingScans.clear();scanResults.clear();structureScans.clear();portalScans.clear();portals.clear();surveyTarget=null;highlight=null;reply(c.getSource(),"Rescanning nearby chunks.");return 1;}));
  var mark=LiteralArgumentBuilder.<Object>literal("mark");
  for(String name:StructureSearch.types(model)){
   mark.then(LiteralArgumentBuilder.<Object>literal(name)
    .then(RequiredArgumentBuilder.<Object,Integer>argument("chunkX",IntegerArgumentType.integer())
     .then(RequiredArgumentBuilder.<Object,Integer>argument("chunkZ",IntegerArgumentType.integer())
      .executes(c->{boolean added=observe(new StructureSearch.Observation(name,IntegerArgumentType.getInteger(c,"chunkX"),IntegerArgumentType.getInteger(c,"chunkZ")));reply(c.getSource(),added?"Recorded "+observed.size()+" structures.":"Duplicate or invalid start chunk.");return 1;}))));
  }
  root.then(mark);
  var slime=LiteralArgumentBuilder.<Object>literal("slime").executes(c->{reply(c.getSource(),"Confirmed slime chunks: "+session.extra.slimeCount()+". Mark only confirmed natural underground slime spawns.");return 1;});
  slime.then(LiteralArgumentBuilder.<Object>literal("mark")
   .then(RequiredArgumentBuilder.<Object,Integer>argument("chunkX",IntegerArgumentType.integer())
    .then(RequiredArgumentBuilder.<Object,Integer>argument("chunkZ",IntegerArgumentType.integer()).executes(c->{
     if(session.running.get()){reply(c.getSource(),"Wait for the current search or stop it before adding evidence.");return 0;}
     session.extra.addSlime(IntegerArgumentType.getInteger(c,"chunkX"),IntegerArgumentType.getInteger(c,"chunkZ"));session.evidenceChanged();lastStructureCount=-1;reply(c.getSource(),"Confirmed slime chunks: "+session.extra.slimeCount());return 1;}))));
  slime.then(LiteralArgumentBuilder.<Object>literal("clear").executes(c->{session.extra.clearSlimes();session.evidenceChanged();lastStructureCount=-1;reply(c.getSource(),"Slime evidence cleared. Rescan if needed.");return 1;}));
  root.then(slime);
  root.then(LiteralArgumentBuilder.<Object>literal("pillars")
   .executes(c->{reply(c.getSource(),"End pillars are collected automatically when visiting the central End island. "+pillarProgress()+"/10.");return 1;})
   .then(LiteralArgumentBuilder.<Object>literal("clear").executes(c->{session.extra.clearPillars();Arrays.fill(endHeights,0);lastStructureCount=-1;reply(c.getSource(),"Pillar evidence cleared.");return 1;}))
   .then(RequiredArgumentBuilder.<Object,String>argument("heights",StringArgumentType.greedyString()).executes(c->{
    if(session.running.get()){reply(c.getSource(),"Wait for the search to finish first.");return 0;}
    try{if(!session.extra.setPillars(SupplementalEvidence.parseHeights(StringArgumentType.getString(c,"heights"))))throw new IllegalArgumentException("No vanilla match.");
     session.evidenceChanged();lastStructureCount=-1;reply(c.getSource(),"End pillar evidence recorded.");return 1;
    }catch(IllegalArgumentException ex){reply(c.getSource(),ex.getMessage());return 0;}
   })));
  root.then(LiteralArgumentBuilder.<Object>literal("hash").then(RequiredArgumentBuilder.<Object,Long>argument("value",LongArgumentType.longArg()).executes(c->{session.hash=LongArgumentType.getLong(c,"value");reply(c.getSource(),"Seed hash recorded.");return 1;})));
  root.then(LiteralArgumentBuilder.<Object>literal("status").executes(c->{reply(c.getSource(),"Surveyed "+structureScans.size()+" chunks; recognized "+observed.size()+" structures; skipped "+skippedOld.size()+" old chunks. "+session.status());return 1;}));
  root.then(LiteralArgumentBuilder.<Object>literal("reset").executes(c->{reset();reply(c.getSource(),"SeedFinder reset.");return 1;}));
  root.then(LiteralArgumentBuilder.<Object>literal("stop").executes(c->{guide=false;session.cancel.set(true);reply(c.getSource(),"Stopped.");return 1;}));
  var crack=LiteralArgumentBuilder.<Object>literal("crack").executes(c->{reply(c.getSource(),session.start("auto"));return 1;});
  for(String mode:List.of("auto","gpu","cpu"))crack.then(LiteralArgumentBuilder.<Object>literal(mode).executes(c->{reply(c.getSource(),session.start(mode));return 1;}));
  root.then(crack);
  root.then(LiteralArgumentBuilder.<Object>literal("lift").then(RequiredArgumentBuilder.<Object,Long>argument("structureSeed",LongArgumentType.longArg()).executes(c->{reply(c.getSource(),session.lift(LongArgumentType.getLong(c,"structureSeed")));return 1;})));
  root.then(LiteralArgumentBuilder.<Object>literal("results").executes(c->{reply(c.getSource(),"Full seed candidates: "+session.worlds+" | lower-48 candidates: "+session.structures);return 1;}));
  dispatcher.register(root);
 }
 private void onChunk(Object world,Object chunk){
  if(disabled)return;
  try{
   String dim=keyId.invoke(worldKey.invoke(world)).toString();
   boolean ow=dim.equals("minecraft:overworld"),nether=dim.equals("minecraft:the_nether");
   boolean end=dim.equals("minecraft:the_end");
   if(!ow&&!nether&&!end)return;
   Session s=session;
   int min=(int)chunkMinY.invoke(chunk);
   if((ow&&min!=-64)||(nether&&min!=0))return;
   Object p=chunkPos.invoke(chunk);
   int cx=chunkX!=null?(int)chunkX.invoke(p):fieldX.getInt(p),cz=chunkZ!=null?(int)chunkZ.invoke(p):fieldZ.getInt(p);
   if(oldNoise!=null&&(boolean)oldNoise.invoke(chunk)){if(ow&&structuresOnly)skippedOld.add(cx+","+cz);return;}
   if(guide){
    if(surveyWork<2&&s.surveyed.add(dim+":"+cx+":"+cz))try{surveyWork++;s.generation.capture(chunk,cx,cz,min,dim);}
    catch(Exception ex){LOG.log(System.Logger.Level.WARNING,"Biome survey skipped: "+ex);}
    try{
     if(ow&&!structuresOnly)scanPortal(chunk,cx,cz,min);
     if((ow&&structuresOnly||end||nether&&!s.running.get())&&!structureScans.contains(dim+":"+cx+","+cz))scheduleScan(world,chunk,cx,cz,min,dim);
    }catch(Throwable e){LOG.log(System.Logger.Level.WARNING,"Landmark scan skipped: "+e);}
   }
   if(end)return;
   if(ow&&s.count(Layer.OVERWORLD)>=512)return;
   if(nether&&s.count(Layer.NETHER_FLOOR)>=128&&s.count(Layer.NETHER_ROOF)>=128)return;
   if(!s.seen.add(dim+":"+cx+":"+cz))return;
   if(ow)collect(chunk,cx,cz,Layer.OVERWORLD,s);
   else{collect(chunk,cx,cz,Layer.NETHER_FLOOR,s);collect(chunk,cx,cz,Layer.NETHER_ROOF,s);}
  }catch(Throwable e){disabled=true;LOG.log(System.Logger.Level.ERROR,"SeedFinder collector disabled: "+e,e);}
 }
 private void collect(Object chunk,int cx,int cz,Layer layer,Session s)throws Exception{
  int added=0;boolean ow=layer==Layer.OVERWORLD;long region=chunkKey(cx>>3,cz>>3);
  int limit=ow?512:128,max=ow?Math.min(8,32-owRegions.getOrDefault(region,0)):16;
  for(int i=0;i<256&&added<max&&s.count(layer)<limit;i++){
   int j=(i*73+19)&255,x=(cx<<4)+(j&15),z=(cz<<4)+(j>>>4);
   Object state=getBlockState.invoke(chunk,blockPos.newInstance(x,layer.y,z));
   if(stateBlock.invoke(state)==bedrock&&s.samples.get(layer).add(new Sample(x,z,layer)))added++;
  }
  if(ow&&added>0)owRegions.merge(region,added,Integer::sum);
 }
 private static final class Session{
  final EnumMap<Layer,Set<Sample>> samples=new EnumMap<>(Layer.class);
  final Set<String> seen=new HashSet<>();
  final AtomicBoolean cancel=new AtomicBoolean(),running=new AtomicBoolean();
  final AtomicLong progress=new AtomicLong();
  final Set<Long> worlds=ConcurrentHashMap.newKeySet(),structures=ConcurrentHashMap.newKeySet();
  final SupplementalEvidence extra=new SupplementalEvidence();
  final GenerationEvidence generation=GenerationEvidence.create();
  final Set<String> surveyed=new HashSet<>();
  boolean canLift(){return count(Layer.OVERWORLD)>=32||hash!=0&&structures.size()<=256||structures.size()<=4&&generation.snapshot().ready();}
  void evidenceChanged(){worlds.removeIf(seed->!extra.matches(seed));structures.removeIf(seed->!extra.matches(seed));}
  volatile String state="idle";
  volatile long hash;
  Session(){for(Layer l:Layer.values())samples.put(l,ConcurrentHashMap.newKeySet());}
  int count(Layer l){return samples.get(l).size();}
  boolean ready(){int f=count(Layer.NETHER_FLOOR),r=count(Layer.NETHER_ROOF);return Math.max(f,r)>=32&&Math.min(f,r)>=16;}
  void liftAll(){
   if(!running.compareAndSet(false,true))return;
   cancel.set(false);state="lifting";progress.set(0);
   daemon(()->{try{var ow=List.copyOf(samples.get(Layer.OVERWORLD));worlds.clear();
    evidenceChanged();refineNether();
    if(structures.size()<=4096){if(hash==0&&ow.size()<32){for(long lower:structures)doLift(lower,ow);}else structures.parallelStream().forEach(lower->doLift(lower,ow));}
    refineHash();refineGeneration();
    }finally{state="validated";running.set(false);}});
  }
  void refine(List<StructureSearch.Observation> obs,GameVersion version){
   if(!running.compareAndSet(false,true))return;
   cancel.set(false);state="Checking structures";
   daemon(()->{try{
    var matches=StructureSearch.refine(structures,obs,version);
    if(!cancel.get()&&!matches.isEmpty()){structures.retainAll(matches);worlds.removeIf(seed->!matches.contains(seed&MASK));}
   }finally{state="validated";running.set(false);}});
  }
  void refineNether(){
   if(structures.size()<2)return;
   var evidence=new ArrayList<>(samples.get(Layer.NETHER_FLOOR));evidence.addAll(samples.get(Layer.NETHER_ROOF));
   if(evidence.size()<8)return;
   Set<Long> matches=new HashSet<>();
   for(long candidate:structures){if(cancel.get())return;if(matchesNether(candidate,evidence))matches.add(candidate);}
   if(!matches.isEmpty())structures.retainAll(matches);
  }
  void refineGeneration(){
   if(worlds.size()<2||worlds.size()>256||hash!=0||cancel.get())return;
   var view=generation.snapshot();
   try{
    Set<Long> matched=new HashSet<>();
    if(view.ready())for(long seed:worlds){if(cancel.get())return;if(view.matches(seed))matched.add(seed);}
    if(!matched.isEmpty())worlds.retainAll(matched);
    if(worlds.size()>1&&view.featureCount()>=2){
     int best=0;Set<Long> scores=new HashSet<>();
     for(long seed:worlds){
      if(cancel.get())return;
      int score=view.featureScore(seed);
      if(score>best){best=score;scores.clear();}
      if(score==best)scores.add(seed);
     }
     // Require strong corroboration; uncertain partial observations never
     // erase the whole candidate set or decide the result on their own.
     if(best>=19&&!scores.isEmpty()&&view.ready())worlds.retainAll(scores);
    }
   }catch(Exception ex){LOG.log(System.Logger.Level.DEBUG,"Generation refinement unavailable: "+ex);}
  }
  void refineHash(){
   long h=hash;if(h==0||worlds.isEmpty())return;
   Set<Long> verified=new HashSet<>();for(long seed:worlds)if(SeedMath.toHash(seed)==h)verified.add(seed);
   if(!verified.isEmpty())worlds.retainAll(verified);
  }
  void startStructures(List<StructureSearch.Observation> obs,GameVersion version){
   if(!running.compareAndSet(false,true))return;
   cancel.set(false);progress.set(0);state="structures";structures.clear();worlds.clear();
   daemon(()->{try{structures.addAll(StructureSearch.search(obs,version,cancel,progress,status->state=status));evidenceChanged();}
   catch(Throwable e){state="Structure search failed";LOG.log(System.Logger.Level.WARNING,"Structure search failed",e);}
   finally{running.set(false);}});
  }
  String status(){return "Biomes "+generation.snapshot().count()+", features "+generation.snapshot().featureCount()+"; Slimes "+extra.slimeCount()+", pillar patterns "+extra.pillarCount()+"; Overworld bedrock "+count(Layer.OVERWORLD)+", Nether floor "+count(Layer.NETHER_FLOOR)+", roof "+count(Layer.NETHER_ROOF)+"; Hash "+(hash!=0?"available":"unavailable")+". "+state+" | Lower "+structures.size()+" | Full "+worlds.size()+(running.get()&&state.equals("Searching structures")?" | "+progress.get()+"%":"");}
  String lift(long lower){
   var obs=List.copyOf(samples.get(Layer.OVERWORLD));if(obs.size()<32&&hash==0&&!generation.snapshot().ready())return "Need Overworld bedrock or biome observations, or a seed hash.";
   if(!running.compareAndSet(false,true))return "A search is running.";
   cancel.set(false);state="lifting";progress.set(0);
   daemon(()->{try{worlds.clear();doLift(lower&MASK,obs);}finally{state=cancel.get()?"cancelled":"Lift complete: "+worlds.size()+" candidates";running.set(false);}});
   return "Validating upper 16 bits; /seedfinder results";
  }
  void doLift(long lower,List<Sample> obs){
   if(!extra.matches(lower))return;
   long h=hash;
   if(h!=0){
    for(long seed:SeedMath.fromHash(lower,h))if(!cancel.get())worlds.add(seed);
    return;
   }
   if(obs.size()>=32){
    long[] hashes=obs.stream().mapToLong(Sample::hash).toArray();
    for(long u=0;u<65536&&!cancel.get();u++){
     long seed=(u<<48)|lower;
     if(BedrockMath.matchesOverworldHashes(seed,hashes))worlds.add(seed);
    }
    return;
   }
   var view=generation.snapshot();
   if(!view.ready()||cancel.get())return;
   state="Checking biomes";
   AtomicLong next=new AtomicLong();
   int n=Math.max(1,Math.min(4,Runtime.getRuntime().availableProcessors()/2));
   ExecutorService pool=Executors.newFixedThreadPool(n);
   List<Future<?>> jobs=new ArrayList<>();
   try {
    for(int i=0;i<n;i++)jobs.add(pool.submit(()->{
      for(long u;(u=next.getAndIncrement())<65536&&!cancel.get();){
       long seed=(u<<48)|lower;
       try{if(view.matches(seed))worlds.add(seed);}catch(Exception ex){throw new CompletionException(ex);}
       progress.incrementAndGet();
      }
    }));
    for(Future<?> job:jobs)job.get();
   } catch(Exception ex){worlds.clear();LOG.log(System.Logger.Level.WARNING,"Biome candidate verification failed",ex);}
   finally{pool.shutdownNow();}
  }

  String start(String mode){
   int f=count(Layer.NETHER_FLOOR),r=count(Layer.NETHER_ROOF);
   if(Math.max(f,r)<32||Math.min(f,r)<16)return "Need 32 rare Nether positions on one layer and 16 on the other.";
   if(!running.compareAndSet(false,true))return "Already running.";
   cancel.set(false);progress.set(0);worlds.clear();
   List<Sample> all=new ArrayList<>(samples.get(Layer.NETHER_FLOOR));all.addAll(samples.get(Layer.NETHER_ROOF));
   Layer primary=f>=r?Layer.NETHER_FLOOR:Layer.NETHER_ROOF;
   Filter filter=new Filter(all,primary);
   daemon(()->{
    try{
     if(!structures.isEmpty()){
      Set<Long> known=new HashSet<>();for(long candidate:structures)if(matchesNether(candidate,all)&&extra.matches(candidate))known.add(candidate);
      if(!known.isEmpty()){
       structures.retainAll(known);
       var ow=List.copyOf(samples.get(Layer.OVERWORLD));
       if(canLift()&&structures.size()<=64){for(long lower:structures)doLift(lower,ow);refineHash();}
       state="Validated "+structures.size()+" lower-48 / "+worlds.size()+" full candidates.";
       return;
      }
     }
     structures.clear();
     LongConsumer hit=layerSeed->{
      if(cancel.get())return;
      for(Sample sample:all)if(sample.layer()==primary&&!matchesLayer(layerSeed,sample))return;
      for(long lower:invertLayer(layerSeed,primary.rule))if(matchesNether(lower,all)&&extra.matches(lower))structures.add(lower);
     };
     if(!mode.equals("cpu")){
      state="GPU";
      try{GpuSearch.search(filter,0,PREFIX_COUNT,cancel,hit,progress::addAndGet);}
      catch(Throwable e){if(cancel.get())return;if(mode.equals("gpu"))throw e;progress.set(0);structures.clear();cpu(filter,hit);}
     }else cpu(filter,hit);
     var ow=List.copyOf(samples.get(Layer.OVERWORLD));
     if(canLift()&&structures.size()<=64){for(long lower:structures)doLift(lower,ow);refineHash();}
     state=cancel.get()?"cancelled":"Complete: "+structures.size()+" lower-48 / "+worlds.size()+" full candidates. /seedfinder results";
     LOG.log(System.Logger.Level.INFO,state);
    }catch(Throwable e){state="failed: "+e.getMessage();LOG.log(System.Logger.Level.WARNING,state);}
    finally{running.set(false);}
   });
   return "Nether search started; CPU can take a long time. /seedfinder status or stop.";
  }
  void cpu(Filter filter,LongConsumer hit)throws Exception{
   int n=Math.max(1,Runtime.getRuntime().availableProcessors()*3/4);state="CPU ("+n+" threads)";
   ExecutorService ex=Executors.newFixedThreadPool(n,r->{Thread t=new Thread(r,"SeedFinder worker");t.setDaemon(true);return t;});
   try{List<Future<?>> jobs=new ArrayList<>();for(int i=0;i<n;i++){
    long from=PREFIX_COUNT*i/n,to=PREFIX_COUNT*(i+1)/n;
    jobs.add(ex.submit(()->filter.scanRange(from,to,cancel,hit,progress::addAndGet)));
   }for(Future<?> job:jobs)job.get();}finally{ex.shutdownNow();}
  }
  static void daemon(Runnable run){Thread t=new Thread(run,"SeedFinder search");t.setDaemon(true);t.start();}
 }
}

package seedfinder.legacy;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import java.lang.reflect.*;
import java.util.logging.Logger;

/** Optional game adapter, with a portable external window for old clients. */
public final class LegacyMod implements ClientModInitializer {
 private final Logger logger=Logger.getLogger("Lyam's No-OP seedfinder");
 private LegacyAuto auto; private boolean triedScanner; private String version;private boolean pressed,broken;
 private static LegacyMod instance;
 private Method key,context;private Object lastClient;private Field worldField,hashField;private Method biomeAccess;private boolean checkedHash;
 public void onInitializeClient(){
  version=FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
  try{
   LegacyEngine.version(version);
   try{key=Class.forName("org.lwjgl.input.Keyboard").getMethod("isKeyDown",int.class);}
   catch(ClassNotFoundException ex){
    Class<?> glfw=Class.forName("org.lwjgl.glfw.GLFW");
    key=glfw.getMethod("glfwGetKey",long.class,int.class);
    context=glfw.getMethod("glfwGetCurrentContext");
   }
   instance=this;
   if(!LegacyEngine.version(version).isOlderThan(ReleaseVersion.v1_14))prepareScanner();
   logger.info("No-OP Seed Finder legacy panel: press F8 or /seedfinder start.");
  }catch(Throwable e){logger.warning("Legacy game adapter unavailable: "+e+". Use the standalone companion.");}
 }
 private void prepareScanner(){
  if(triedScanner)return;triedScanner=true;
  try{auto=new LegacyAuto(version);logger.info("Automatic scanner ready: "+auto.patterns.families+"; "+auto.patterns.templates+" templates");}
  catch(Throwable ex){logger.log(java.util.logging.Level.WARNING,"Automatic scanner unavailable",ex);}
 }
 public static void launchEarly(){if(instance==null)new LegacyMod().onInitializeClient();}
 public static void clientTick(Object client){if(instance!=null)instance.tick(client);}
 public static boolean command(String raw){
  String cmd=raw.trim();
  if(!cmd.equals("/seedfinder")&&!cmd.startsWith("/seedfinder "))return false;
  if(instance!=null){
   if(cmd.equals("/seedfinder manual"))instance.openPanel();
   else if(instance.auto!=null)instance.auto.command(cmd);
   else if(cmd.equals("/seedfinder start")||cmd.startsWith("/seedfinder start ")||cmd.equals("/seedfinder overworld")||cmd.equals("/seedfinder nether")||cmd.equals("/seedfinder"))instance.openPanel();
  }
  return true;
 }
 private void openPanel(){
  Long hash=null;
  if(lastClient!=null&&LegacyEngine.version(version).isNewerOrEqualTo(ReleaseVersion.v1_15))try{
   if(!checkedHash){
    checkedHash=true;
    MappingResolver m=FabricLoader.getInstance().getMappingResolver();
    Class<?> mc=lastClient.getClass();
    worldField=mc.getField(m.mapFieldName("intermediary","net.minecraft.class_310","field_1687","Lnet/minecraft/class_638;"));
    Class<?> world=Class.forName(m.mapClassName("intermediary","net.minecraft.class_1937"));
    Class<?> b=Class.forName(m.mapClassName("intermediary","net.minecraft.class_4543"));
    biomeAccess=world.getMethod(m.mapMethodName("intermediary","net.minecraft.class_4538","method_22385","()Lnet/minecraft/class_4543;"));
    hashField=b.getDeclaredField(m.mapFieldName("intermediary","net.minecraft.class_4543","field_20641","J"));hashField.setAccessible(true);
   }
   if(worldField!=null&&biomeAccess!=null&&hashField!=null){
    Object world=worldField.get(lastClient);
    if(world!=null){long h=hashField.getLong(biomeAccess.invoke(world));if(h!=0)hash=h;}
   }
  }catch(Exception ignored){}
  LegacyWindow.open(version,hash);
 }
 private void tick(Object client){
  if(broken)return;
  lastClient=client;
  if(!triedScanner)prepareScanner();
  try{
   long win=context==null?0L:(Long)context.invoke(null);
   boolean down=context==null?(Boolean)key.invoke(null,66):win!=0&&((Integer)key.invoke(null,win,297))==1;
   if(down&&!pressed){if(auto!=null){if(auto.active){auto.cancel();auto.say("Seedfinder stopped.");}else auto.start();}else openPanel();}
   pressed=down;
   if(auto!=null)try{auto.tick(client);}catch(Throwable e){auto.cancel();logger.warning("Automatic scanner stopped: "+e);auto=null;}
  }catch(Throwable e){broken=true;logger.warning("F8 unavailable: "+e);}
 }
}

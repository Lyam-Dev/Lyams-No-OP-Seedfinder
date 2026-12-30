package verify;
import java.lang.reflect.*;
import net.fabricmc.loader.api.FabricLoader;
public final class Check {
 static Field f(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
 public static void run(){
  String v=FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
  try{
   Class<?> mod=Class.forName("seedfinder.legacy.LegacyMod");
   Object instance=f(mod,"instance").get(null);if(instance==null)throw new AssertionError("Legacy instance missing");
   if(v.startsWith("1.8")||v.startsWith("1.12")||v.startsWith("1.13")){
    Class<?> bootstrap=Class.forName("net.minecraft.unmapped.C_32220415");
    bootstrap.getMethod("m_84022598").invoke(null);
    Method prepare=mod.getDeclaredMethod("prepareScanner");prepare.setAccessible(true);prepare.invoke(instance);
   }
   Object auto=f(mod,"auto").get(instance);if(auto==null)throw new AssertionError("Automatic collector missing");
   Object game=f(auto.getClass(),"game").get(auto);
   Object patterns=f(auto.getClass(),"patterns").get(auto);
   boolean early=v.startsWith("1.8")||v.startsWith("1.12")||v.startsWith("1.13");
   Class<?> blocks=Class.forName(early?"net.minecraft.unmapped.C_53524147":"net.minecraft.class_2246");
   Object obs=blocks.getField(early?"f_17954586":"field_10540").get(null);
   Method defaultState=obs.getClass().getMethod(early?"m_52891069":"method_9564");
   Method state=game.getClass().getDeclaredMethod("state",Object.class);state.setAccessible(true);
   Object actual=state.invoke(game,defaultState.invoke(obs));
   if(!"obsidian".equals(actual))throw new AssertionError("Actual block ID: "+actual);
   if(v.startsWith("1.8")||v.startsWith("1.12")){
    Object clay=blocks.getField("f_61414588").get(null);
    Object orange=clay.getClass().getMethod("m_28027445",int.class).invoke(clay,1);
    Object blue=clay.getClass().getMethod("m_28027445",int.class).invoke(clay,11);
    if(!"orange_terracotta".equals(state.invoke(game,orange))||!"blue_terracotta".equals(state.invoke(game,blue)))throw new AssertionError("Legacy clay metadata");
   }

   int n=f(patterns.getClass(),"templates").getInt(patterns);
   java.util.Set<?> families=(java.util.Set<?>)f(patterns.getClass(),"families").get(patterns);
   if(!families.contains("desert_temple")||!families.contains("village")||!families.contains("monument"))throw new AssertionError(families.toString());
   if(!v.startsWith("1.8")&&!v.startsWith("1.9")&&n==0)throw new AssertionError("Expected local templates");
   String cls=v.startsWith("1.8")||v.startsWith("1.12")||v.startsWith("1.13")?"net.minecraft.unmapped.C_57778754":"net.minecraft.class_746";
   Class<?> player=Class.forName(cls);
   if(!java.util.Arrays.toString(player.getDeclaredMethods()).contains("seedfinder$chat"))throw new AssertionError("Chat hook missing");
   if(!(Boolean)mod.getMethod("command",String.class).invoke(null,"/seedfinder start"))throw new AssertionError("Start command");
   if(!f(auto.getClass(),"active").getBoolean(auto))throw new AssertionError("Guide not active");
   mod.getMethod("command",String.class).invoke(null,"/seedfinder stop");
   if(f(auto.getClass(),"active").getBoolean(auto))throw new AssertionError("Guide did not stop");
   System.out.println("LYAM AUTO PROBE PASS "+v+": "+n+" templates "+families+"; actual obsidian registry ID, automatic scan binding, local chat start/stop");
  }catch(Throwable e){throw new RuntimeException("LYAM AUTO PROBE FAIL "+v,e);}
 }
}

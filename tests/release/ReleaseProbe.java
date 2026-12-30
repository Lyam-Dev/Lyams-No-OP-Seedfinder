package verify;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
public final class ReleaseProbe implements ClientModInitializer{
 static Field f(Class<?> c,String name)throws Exception{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}
 public void onInitializeClient(){
  String v=FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
  try{
   String release=FabricLoader.getInstance().getModContainer("noop_seed_finder").get().getMetadata().getVersion().getFriendlyString();
   if(!release.equals("1.0.0"))throw new AssertionError("Wrong release "+release);
   if(v.startsWith("1.14.") || v.startsWith("1.16.") || v.startsWith("1.17.")){
    Class<?> mod=Class.forName("seedfinder.legacy.LegacyMod");
    if(f(mod,"instance").get(null)==null)throw new AssertionError("Legacy adapter inactive");
    Class<?> player=Class.forName("net.minecraft.class_746");
    String methods=java.util.Arrays.toString(player.getDeclaredMethods());
    if(!methods.contains("seedfinder$chat"))throw new AssertionError("Legacy chat hook absent");
    Class<?> engine=Class.forName("seedfinder.shared.MixedSearch");
    if(engine==null)throw new AssertionError("Shared solver absent");
    System.out.println("LYAM RELEASE PROBE PASS "+v+"; legacy adapter, chat hook, shared solver, release 1.0.0");
    return;
   }
   Class<?> cls=Class.forName("seedfinder.portable.PortableMod");
   Object instance=f(cls,"instance").get(null);
   if(instance==null||f(cls,"disabled").getBoolean(instance))throw new AssertionError("Portable adapter inactive");
   Object template=f(cls,"templates").get(instance);
   if(template==null)throw new AssertionError("Template scanner unavailable");
   Class<?> t=template.getClass();
   int count=f(t,"templates").getInt(template);
   java.util.Set<?> families=(java.util.Set<?>)f(t,"families").get(template);
   if(count<25||!families.containsAll(java.util.Arrays.asList("village","ruined_portal","shipwreck","ocean_ruin","mansion")))throw new AssertionError("Templates: "+count+" "+families);
   Method block=cls.getDeclaredMethod("namedBlock",String.class,String.class);block.setAccessible(true);
   Object obsidian=block.invoke(instance,"OBSIDIAN","field_10540");
   Method group=t.getDeclaredMethod("blockGroup",Object.class);group.setAccessible(true);
   String actual=(String)group.invoke(template,obsidian);
   if(!"obsidian".equals(actual))throw new AssertionError("Actual block recognition: "+obsidian+" -> "+actual);
   Class<?> listener=Class.forName(v.startsWith("26.")?"net.minecraft.client.multiplayer.ClientPacketListener":"net.minecraft.class_634");
   if(!java.util.Arrays.toString(listener.getDeclaredMethods()).contains("seedfinder$suggestions"))throw new AssertionError("Missing command suggestion hook");
   com.mojang.brigadier.CommandDispatcher<Object> commandTree=new com.mojang.brigadier.CommandDispatcher<>();
   commandTree.register(com.mojang.brigadier.builder.LiteralArgumentBuilder.<Object>literal("help").executes(c->42));
   if(v.startsWith("26.4")){
    Class<?> box=Class.forName("net.minecraft.commands.SuggestionBox");
    Constructor<?> constructor=box.getDeclaredConstructor(com.mojang.brigadier.CommandDispatcher.class);constructor.setAccessible(true);
    cls.getMethod("advertiseSuggestionBox",Object.class).invoke(null,constructor.newInstance(commandTree));
    if(!java.util.Arrays.toString(listener.getDeclaredMethods()).contains("seedfinder$modernSuggestions"))throw new AssertionError("Missing modern suggestions injection");
   }else cls.getMethod("advertiseCommands",com.mojang.brigadier.CommandDispatcher.class).invoke(null,commandTree);
   var parsed=commandTree.parse("seedfinder start ",new Object());
   var completions=commandTree.getCompletionSuggestions(parsed).get();
   if(completions.getList().size()!=2)throw new AssertionError("Missing route choices "+completions);
   if(commandTree.execute("help",new Object())!=42)throw new AssertionError("Server tree overwritten");
   if(commandTree.execute("seedfinder start overworld",new Object())!=1||!f(cls,"guide").getBoolean(instance))throw new AssertionError("Route choice did not start guide");
   if(!(Boolean)cls.getMethod("handleCommand",String.class,boolean.class).invoke(null,"/seedfinder start overworld",true))throw new AssertionError("Route failed");
   boolean hash=f(cls,"zoomSeed").get(instance)!=null;
   System.out.println("LYAM RELEASE PROBE PASS "+v+"; "+count+" local templates "+families+"; actual block ID, both route suggestions, local route execution, preserved server command, hash binding "+hash+", route hook, release 1.0.0");
  }catch(Throwable e){throw new RuntimeException("LYAM RELEASE PROBE FAIL "+v,e);}
 }
}

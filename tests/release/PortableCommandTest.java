import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.lang.reflect.*;
import java.util.*;
import seedfinder.portable.PortableMod;
import seedfinder.portable.StructureSearch;

/** Direct test of local route parsing, including the actual modern suggestion wrapper. */
public class PortableCommandTest {
 static Field field(String name)throws Exception{Field f=PortableMod.class.getDeclaredField(name);f.setAccessible(true);return f;}
 static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
 public static void main(String[] args)throws Exception{
  String version=args[0];
  PortableMod mod=new PortableMod();
  field("instance").set(null,mod);
  field("model").set(mod,StructureSearch.version(version));
  field("version").set(mod,version);
  Method register=PortableMod.class.getDeclaredMethod("register",CommandDispatcher.class);
  register.setAccessible(true);register.invoke(mod,field("localCommands").get(mod));
  CommandDispatcher<Object> server=new CommandDispatcher<>();
  server.register(LiteralArgumentBuilder.<Object>literal("help").executes(c->42));
  if(version.startsWith("26.4")){
   Class.forName("net.minecraft.SharedConstants").getMethod("tryDetectVersion").invoke(null);
   Class.forName("net.minecraft.server.Bootstrap").getMethod("bootStrap").invoke(null);
   var box=Class.forName("net.minecraft.commands.SuggestionBox");
   var cons=box.getDeclaredConstructor(CommandDispatcher.class);cons.setAccessible(true);
   PortableMod.advertiseSuggestionBox(cons.newInstance(server));
  }else PortableMod.advertiseCommands(server);
  Object source=new Object();
  var choices=server.getCompletionSuggestions(server.parse("seedfinder start ",source)).get();
  Set<String> results=new HashSet<>();
  for(var choice:choices.getList())results.add(choice.getText());
  check(results.equals(Set.of("nether","overworld")),"Route suggestions: "+results);
  check(server.execute("help",source)==42,"Server tree replaced");
  check(PortableMod.handleCommand("/seedfinder start",true),"Start");
  check(PortableMod.handleCommand("/seedfinder start nether",true)&&field("guide").getBoolean(mod)&&!field("structuresOnly").getBoolean(mod),"Nether");
  check(PortableMod.handleCommand("/seedfinder start overworld",true)&&field("guide").getBoolean(mod)&&field("structuresOnly").getBoolean(mod),"Overworld");
  check(PortableMod.handleCommand("/seedfinder stop",true)&&!field("guide").getBoolean(mod),"Stop");
  System.out.println("PASS "+version+" actual command tree: both route suggestions, both routes, start/stop interception, server command preserved");
 }
}

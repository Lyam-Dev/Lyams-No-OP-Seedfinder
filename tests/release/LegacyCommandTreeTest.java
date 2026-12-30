import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import seedfinder.legacy.LegacyCommandTree;
public class LegacyCommandTreeTest {
 public static void main(String[] args)throws Exception{
  CommandDispatcher<Object> d=new CommandDispatcher<>();
  d.register(LiteralArgumentBuilder.<Object>literal("help").executes(c->7));
  LegacyCommandTree.advertise(d);LegacyCommandTree.advertise(d);
  String[] commands={"seedfinder start","seedfinder start overworld","seedfinder start nether","seedfinder status","seedfinder stop","seedfinder results","seedfinder rescan","seedfinder manual","seedfinder slime mark -3 20","seedfinder pillars 76 79 82 85 88 91 94 97 100 103"};
  for(String s:commands)if(d.execute(s,new Object())!=1)throw new AssertionError(s);
  var suggestions=d.getCompletionSuggestions(d.parse("seedfinder start ",new Object())).get();
  if(suggestions.getList().size()!=2||d.execute("help",new Object())!=7||d.getRoot().getChildren().size()!=2)throw new AssertionError("completion or server command");
  System.out.println("PASS ten legacy Brigadier commands, both route suggestions, idempotence and server commands");
 }
}

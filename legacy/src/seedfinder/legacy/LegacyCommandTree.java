package seedfinder.legacy;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
public final class LegacyCommandTree {
 private LegacyCommandTree(){}
 public static void advertise(CommandDispatcher<Object> d){
  if(d==null||d.getRoot().getChild("seedfinder")!=null)return;
  LiteralArgumentBuilder<Object> root=LiteralArgumentBuilder.<Object>literal("seedfinder").executes(c->{LegacyMod.command("/seedfinder");return 1;});
  LiteralArgumentBuilder<Object> start=LiteralArgumentBuilder.<Object>literal("start").executes(c->{LegacyMod.command("/seedfinder start");return 1;});
  for(String route:new String[]{"overworld","nether"})
   start.then(LiteralArgumentBuilder.<Object>literal(route).executes(c->{LegacyMod.command("/seedfinder start "+route);return 1;}));
  root.then(start);
  for(String action:new String[]{"overworld","nether","status","rescan","stop","results","manual"})
   root.then(LiteralArgumentBuilder.<Object>literal(action).executes(c->{LegacyMod.command("/seedfinder "+action);return 1;}));
  for(String action:new String[]{"slime","pillars"})
   root.then(LiteralArgumentBuilder.<Object>literal(action).executes(c->{LegacyMod.command("/seedfinder "+action);return 1;})
    .then(RequiredArgumentBuilder.<Object,String>argument("evidence",StringArgumentType.greedyString()).executes(c->{LegacyMod.command("/seedfinder "+action+" "+StringArgumentType.getString(c,"evidence"));return 1;})));
  d.register(root);
 }
}

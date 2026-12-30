package seedfinder.legacy.hooks;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import seedfinder.legacy.LegacyMod;
@Mixin(targets="net.minecraft.class_634",remap=false)
public abstract class Suggestions {
 @Inject(method="method_2886()Lcom/mojang/brigadier/CommandDispatcher;",at=@At("RETURN"),require=0,remap=false)
 private void seedfinder$suggestions(CallbackInfoReturnable<CommandDispatcher<Object>> cir){
  seedfinder.legacy.LegacyCommandTree.advertise(cir.getReturnValue());
 }
}

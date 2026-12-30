package seedfinder.portable.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import seedfinder.portable.PortableMod;
import com.mojang.brigadier.CommandDispatcher;
@Mixin(targets="net.minecraft.class_634",remap=false)
public abstract class NetworkIntermediary {
 @Inject(method="method_45730(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$command(String command,CallbackInfo ci){if(PortableMod.handleCommand(command,false))ci.cancel();}
 @Inject(method={"method_45730(Ljava/lang/String;)Z","method_45731(Ljava/lang/String;)Z"},at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$commandBool(String command,CallbackInfoReturnable<Boolean> ci){if(PortableMod.handleCommand(command,false))ci.setReturnValue(true);}
 @Inject(method="method_45729(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$chat(String message,CallbackInfo ci){if(PortableMod.handleCommand(message,true))ci.cancel();}
 @Inject(method="method_71927(Ljava/lang/String;Lnet/minecraft/class_437;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$clickedCommand(String command,@Coerce Object screen,CallbackInfo ci){if(PortableMod.handleCommand(command,false))ci.cancel();}
 @Inject(method="method_2886()Lcom/mojang/brigadier/CommandDispatcher;",at=@At("RETURN"),require=0,remap=false)
 private void seedfinder$suggestions(CallbackInfoReturnable<CommandDispatcher<?>> cir){PortableMod.advertiseCommands(cir.getReturnValue());}
}

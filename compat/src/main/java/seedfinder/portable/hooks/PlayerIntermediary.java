package seedfinder.portable.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import seedfinder.portable.PortableMod;
@Mixin(targets="net.minecraft.class_746",remap=false)
public abstract class PlayerIntermediary {
 @Inject(method="method_3142(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$chat(String message,CallbackInfo ci){if(PortableMod.handleCommand(message,true))ci.cancel();}
 @Inject(method="method_44099(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$command(String message,CallbackInfo ci){if(PortableMod.handleCommand(message,false))ci.cancel();}
 @Inject(method="method_44099(Ljava/lang/String;)Z",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$commandBool(String message,CallbackInfoReturnable<Boolean> ci){if(PortableMod.handleCommand(message,false))ci.setReturnValue(true);}
 @Inject(method="method_44098(Ljava/lang/String;Lnet/minecraft/class_2561;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$signedCommand(String message,@Coerce Object preview,CallbackInfo ci){if(PortableMod.handleCommand(message,false))ci.cancel();}
}

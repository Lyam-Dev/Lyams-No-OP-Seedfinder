package seedfinder.legacy.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import seedfinder.legacy.LegacyMod;
@Mixin(targets="net.minecraft.unmapped.C_57778754",remap=false)
public abstract class EarlyChat {
 @Inject(method="m_83442988(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
 private void seedfinder$chat(String message,CallbackInfo ci){if(LegacyMod.command(message))ci.cancel();}
}

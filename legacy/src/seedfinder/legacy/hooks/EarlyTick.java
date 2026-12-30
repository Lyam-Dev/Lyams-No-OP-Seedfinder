package seedfinder.legacy.hooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import seedfinder.legacy.LegacyMod;

/** Lifecycle bridge for the Calamus-mapped pre-1.14 Minecraft client. */
@Mixin(targets="net.minecraft.client.Minecraft",remap=false)
public abstract class EarlyTick {
    @Inject(method="m_81815981()V",at=@At("HEAD"),remap=false)
    private void seedfinder$init(CallbackInfo info){LegacyMod.launchEarly();}
    @Inject(method="m_67975642()V",at=@At("RETURN"),remap=false)
    private void seedfinder$tick(CallbackInfo info){LegacyMod.clientTick(this);}
}

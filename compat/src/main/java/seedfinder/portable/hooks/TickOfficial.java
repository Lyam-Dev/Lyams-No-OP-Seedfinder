package seedfinder.portable.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import seedfinder.portable.PortableMod;
@Mixin(targets="net.minecraft.client.Minecraft",remap=false)
public abstract class TickOfficial {
 @Inject(method="tick()V",at=@At("RETURN"),remap=false)
 private void seedfinder$tick(CallbackInfo ci){PortableMod.clientTick(this);}
}

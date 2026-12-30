package seedfinder.portable.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import seedfinder.portable.PortableMod;
@Mixin(targets="net.minecraft.class_310",remap=false)
public abstract class TickIntermediary {
 @Inject(method="method_1574()V",at=@At("RETURN"),remap=false)
 private void seedfinder$tick(CallbackInfo ci){PortableMod.clientTick(this);}
}

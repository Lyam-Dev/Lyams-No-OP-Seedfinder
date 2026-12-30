package seedfinder.legacy.hooks;
import com.mojang.brigadier.CommandDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="net.minecraft.unmapped.C_88014908",remap=false)
public abstract class EarlySuggestions {
 @Inject(method="m_98278411()Lcom/mojang/brigadier/CommandDispatcher;",at=@At("RETURN"),require=0,remap=false)
 private void seedfinder$suggestions(CallbackInfoReturnable<CommandDispatcher<Object>> cir){
  seedfinder.legacy.LegacyCommandTree.advertise(cir.getReturnValue());
 }
}

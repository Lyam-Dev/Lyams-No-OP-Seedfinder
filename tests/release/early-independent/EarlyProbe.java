package verify.hook;
import verify.Check;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="net.minecraft.client.Minecraft",remap=false,priority=500)
public class EarlyProbe {
 @Inject(method="m_81815981()V",at=@At("HEAD"),remap=false)
 private void verify$start(CallbackInfo ci){
  try {
   Class<?> game=Class.forName("net.minecraft.client.Minecraft");
   String methods=java.util.Arrays.toString(game.getDeclaredMethods());
   if(!methods.contains("seedfinder$init")||!methods.contains("seedfinder$tick"))throw new AssertionError("Early lifecycle hooks missing");
   Class.forName("seedfinder.legacy.LegacyMod").getMethod("launchEarly").invoke(null);
   Check.run();
  } catch(Exception ex){throw new RuntimeException("LYAM EARLY PROBE FAIL",ex);}
 }
}

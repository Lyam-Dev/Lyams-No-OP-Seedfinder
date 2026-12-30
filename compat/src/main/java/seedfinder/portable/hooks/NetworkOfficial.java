package seedfinder.portable.hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.mojang.brigadier.CommandDispatcher;
import seedfinder.portable.PortableMod;
@Mixin(targets="net.minecraft.client.multiplayer.ClientPacketListener",remap=false)
public abstract class NetworkOfficial {
 @Inject(method="sendCommand(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,remap=false)
 private void seedfinder$command(String command,CallbackInfo ci){if(PortableMod.handleCommand(command,false))ci.cancel();}
 @Inject(method="sendChat(Ljava/lang/String;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
 private void seedfinder$chat(String message,CallbackInfo ci){if(PortableMod.handleCommand(message,true))ci.cancel();}
 @Inject(method="sendUnattendedCommand(Ljava/lang/String;Lnet/minecraft/client/gui/screens/Screen;)V",at=@At("HEAD"),cancellable=true,remap=false)
 private void seedfinder$clickedCommand(String command,@Coerce Object screen,CallbackInfo ci){if(PortableMod.handleCommand(command,false))ci.cancel();}
 @Inject(method="getCommands()Lcom/mojang/brigadier/CommandDispatcher;",at=@At("RETURN"),require=0,remap=false)
 private void seedfinder$suggestions(CallbackInfoReturnable<CommandDispatcher<?>> cir){PortableMod.advertiseCommands(cir.getReturnValue());}
 @Inject(method="commandSuggestions()Lnet/minecraft/commands/SuggestionBox;",at=@At("RETURN"),require=0,remap=false)
 private void seedfinder$modernSuggestions(CallbackInfoReturnable<Object> cir){PortableMod.advertiseSuggestionBox(cir.getReturnValue());}
}

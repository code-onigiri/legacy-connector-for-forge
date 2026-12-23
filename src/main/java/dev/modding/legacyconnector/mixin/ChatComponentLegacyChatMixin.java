package dev.modding.legacyconnector.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A mod's own chat screen (a 1.12.2 {@code GuiChat} subclass, shown as a legacy screen) opens the chat as the game's chat screen does: in
 * 1.12.2 the chat window showed its whole history and took clicks while any {@code GuiChat} was open. The modern chat asks only for its own
 * screen.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentLegacyChatMixin {
    @Inject(method = "isChatFocused", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$legacyChatScreen(CallbackInfoReturnable<Boolean> cir) {
        if (legacyconnector.v1_12_2.net.minecraft.client.gui.GuiNewChat.mcc$legacyChatOpen()) cir.setReturnValue(true);
    }
}

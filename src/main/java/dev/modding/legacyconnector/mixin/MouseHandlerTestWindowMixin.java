package dev.modding.legacyconnector.mixin;

import net.minecraft.client.MouseHandler;
import dev.modding.legacyconnector.v1_7_10.client.TestWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An unattended test client never captures the developer's mouse ({@link TestWindow}). */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerTestWindowMixin {
    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$noGrabInTests(CallbackInfo ci) {
        if (TestWindow.hidden()) ci.cancel();
    }
}

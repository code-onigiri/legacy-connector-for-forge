package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.Gui;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.Client.CROSSHAIR}): 1.12.2 coremods answer the camera mode the crosshair is drawn in
 * ({@code GuiIngame.renderAttackIndicator}, 1.21's {@code Gui.renderCrosshair}, its first-person check). A no-op without such a hook.
 */
@CoremodHook
@Mixin(Gui.class)
public abstract class GuiCrosshairHookModern1122bMixin {
    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"), require = 0)
    private boolean legacyconnector$coremodModernCrosshairMode(CameraType instance, Operation<Boolean> original) {
        boolean value = original.call(instance);
        return CoremodSitesModern1122b.Client.CROSSHAIR.listed() ? CoremodSitesModern1122b.Client.crosshairFirstPerson(value) : value;
    }
}

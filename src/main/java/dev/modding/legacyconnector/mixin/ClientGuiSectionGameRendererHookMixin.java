package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.profiling.ProfilerFiller;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.renderer.GameRenderer;

/**
 * Coremod hook site of 1.7.10's {@code Profiler.startSection} (generic, {@link CoremodSitesClientGui#PROFILE}): a profiler section the game opens
 * while it draws the GUI runs its hooks in that GUI draw (1.7.10's watchers of such sections draw on the HUD). No-op without such hooks.
 * Here: the "gui" section of {@code GameRenderer.render} (1.7.10's {@code EntityRenderer.updateCameraAndRender}), right before the HUD and its
 * {@code hideGui} check.
 */
@CoremodHook
@Mixin(GameRenderer.class)
public abstract class ClientGuiSectionGameRendererHookMixin {
    @WrapOperation(method = "render(FJZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V"), require = 0)
    private void legacyconnector$coremodGuiSection(ProfilerFiller profiler, String name, Operation<Void> original, @Local GuiGraphics graphics) {
        if (!CoremodSitesClientGui.PROFILE.listed()) {
            original.call(profiler, name);
            return;
        }
        GuiGraphics previous = CoremodSitesClientGui.guiSection(graphics);
        try {
            original.call(profiler, name);
        } finally {
            CoremodSitesClientGui.guiSection(previous);
        }
    }
}

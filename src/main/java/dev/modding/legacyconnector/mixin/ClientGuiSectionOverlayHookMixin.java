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
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.DebugScreenOverlay;

/**
 * Coremod hook site of 1.7.10's {@code Profiler.startSection} (generic, {@link CoremodSitesClientGui#PROFILE}): a profiler section the game opens
 * while it draws the GUI runs its hooks in that GUI draw (1.7.10's watchers of such sections draw on the HUD). No-op without such hooks.
 * Here: the F3 screen ("debug"), the chat ("chat") and the boss bars ("bossHealth"), each the first thing of its {@code render}.
 */
@CoremodHook
@Mixin({DebugScreenOverlay.class, ChatComponent.class, BossHealthOverlay.class})
public abstract class ClientGuiSectionOverlayHookMixin {
    @WrapOperation(method = {"render(Lnet/minecraft/client/gui/GuiGraphics;)V", "render(Lnet/minecraft/client/gui/GuiGraphics;IIIZ)V"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V"), require = 0)
    private void legacyconnector$coremodOverlaySection(ProfilerFiller profiler, String name, Operation<Void> original, @Local(argsOnly = true) GuiGraphics graphics) {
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

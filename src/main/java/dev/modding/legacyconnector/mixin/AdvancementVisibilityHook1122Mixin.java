package dev.modding.legacyconnector.mixin;

import net.minecraft.advancements.Advancement;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Coremod hook site (generic, {@code CoremodSitesGame1122b.VISIBILITY}): each advancement's visibility, as 1.12.2's shouldBeVisible answered it. */
@CoremodHook
@Mixin(AdvancementVisibilityEvaluator.class)
public abstract class AdvancementVisibilityHook1122Mixin {
    @ModifyArg(method = "evaluateVisibility(Lnet/minecraft/advancements/Advancement;Lit/unimi/dsi/fastutil/Stack;Ljava/util/function/Predicate;"
            + "Lnet/minecraft/server/advancements/AdvancementVisibilityEvaluator$Output;)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/advancements/AdvancementVisibilityEvaluator$Output;accept(Lnet/minecraft/advancements/Advancement;Z)V"),
            index = 1, require = 0)
    private static boolean legacyconnector$coremodVisible(Advancement node, boolean visible) {
        return CoremodSitesGame1122b.VISIBILITY.listed() ? CoremodSitesGame1122b.visible(node, visible) : visible;
    }
}

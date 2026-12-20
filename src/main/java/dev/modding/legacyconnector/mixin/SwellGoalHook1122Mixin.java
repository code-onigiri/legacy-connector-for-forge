package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.CREEPER_SWELLS}, {@code CREEPER_TARGET}): 1.12.2 coremods keep a creeper from swelling near a target that does not see it, and stop the swelling when the target does not count. A no-op without such a hook.
 */
@CoremodHook
@Mixin(SwellGoal.class)
public abstract class SwellGoalHook1122Mixin {
    @Shadow @Final private Creeper creeper;
    @Shadow private LivingEntity target;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodCreeperSwells(CallbackInfoReturnable<Boolean> cir) {
        // 1.12.2's hook sits on the "target close by" path only, not on "already swelling"
        if (!CoremodSitesMore1122.CREEPER_SWELLS.listed() || !cir.getReturnValueZ() || creeper.getSwellDir() > 0) return;
        if (!CoremodSitesMore1122.creeperSwells(creeper)) cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodCreeperTarget(CallbackInfo ci) {
        if (!CoremodSitesMore1122.CREEPER_TARGET.listed() || CoremodSitesMore1122.creeperKeepsTarget(creeper, target)) return;
        creeper.setSwellDir(-1);
        ci.cancel();
    }
}

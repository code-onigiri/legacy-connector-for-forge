package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import dev.modding.legacyconnector.v1_7_10.bridge.LegacyPathing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.TARGET_CANDIDATE}/{@code TARGET_CHOSEN}): 1.7.10 coremods vetoed or replaced the target a
 * mob's nearest-target task found (the hooks see a legacy task of the mob). The veto applies to the target found, not to each candidate. No-ops
 * without such hooks.
 */
@CoremodHook
@Mixin(NearestAttackableTargetGoal.class)
public abstract class TargetChosenHookMixin extends TargetGoal {
    @Shadow @Final protected Class<?> targetType;
    @Shadow protected LivingEntity target;

    private TargetChosenHookMixin(Mob mob) {
        super(mob, false);
    }

    @Inject(method = "findTarget", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodTarget(CallbackInfo ci) {
        if (CoremodSitesWorld.TARGET_CANDIDATE.listed() || CoremodSitesWorld.TARGET_CHOSEN.listed()) {
            target = LegacyPathing.targetChosen(this, mob, targetType, target);
        }
    }
}

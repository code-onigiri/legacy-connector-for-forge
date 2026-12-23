package dev.modding.legacyconnector.mixin;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.server.PlayerAdvancements;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Coremod hook site (generic, {@code CoremodSitesGame1122b.CRITERION_GRANT}): 1.12.2's ICriterionTrigger.Listener.grantCriterion is 1.20.1's Listener.run. */
@CoremodHook
@Mixin(CriterionTrigger.Listener.class)
public abstract class CriterionListenerHook1122Mixin {
    @org.spongepowered.asm.mixin.Shadow private net.minecraft.advancements.Advancement advancement;
    @org.spongepowered.asm.mixin.Shadow private String criterion;

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodCriterionGrant(PlayerAdvancements advancements, CallbackInfo ci) {
        if (!CoremodSitesGame1122b.CRITERION_GRANT.listed()) return;
        var player = ((PlayerAdvancementsPlayerAccess) advancements).legacyconnector$player();
        if (CoremodSitesGame1122b.criterionGrantCancelled(advancements, player, this.advancement, this.criterion)) ci.cancel();
    }
}

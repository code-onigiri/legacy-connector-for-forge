package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesModern1122b.PEACEFUL_HEAL/PEACEFUL_HUNGER}): 1.12.2 coremods decide the health and the food a player
 * regains in peaceful difficulty ({@code EntityPlayer.onLivingUpdate}, 1.21's {@code Player.aiStep}): the hooks answer an event that cancels the step or
 * changes its amount. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Player.class)
public abstract class PlayerRegenHookModern1122bMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"), require = 0)
    private void legacyconnector$coremodModernPeacefulHeal(Player instance, float amount, Operation<Void> original) {
        if (!CoremodSitesModern1122b.PEACEFUL_HEAL.listed()) {
            original.call(instance, amount);
            return;
        }
        float changed = CoremodSitesModern1122b.peacefulHeal(instance, amount);
        if (!Float.isNaN(changed)) original.call(instance, changed);
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;setFoodLevel(I)V"), require = 0)
    private void legacyconnector$coremodModernPeacefulHunger(FoodData instance, int level, Operation<Void> original) {
        if (!CoremodSitesModern1122b.PEACEFUL_HUNGER.listed()) {
            original.call(instance, level);
            return;
        }
        // the game adds 1 to the food level here; the hook's event says how much (or nothing)
        int added = CoremodSitesModern1122b.peacefulHunger((Player) (Object) this, 1);
        if (added == Integer.MIN_VALUE) return;
        original.call(instance, added == 1 ? level : instance.getFoodLevel() + added);
    }
}

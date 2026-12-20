package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.CAN_EAT}): 1.7.10 coremods decided in place of "is the player hungry" whether a player
 * may eat (eating while full). Both sides, as in 1.7.10 (the client starts eating). A no-op without such hooks.
 */
@CoremodHook
@Mixin(Player.class)
public abstract class PlayerCanEatHookMixin {
    @WrapOperation(method = "canEat", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;needsFood()Z"), require = 0)
    private boolean legacyconnector$coremodCanEat(FoodData food, Operation<Boolean> original, boolean canAlwaysEat) {
        if (CoremodSitesWorld.CAN_EAT.listed()) {
            Boolean answer = CoremodSitesWorld.canEat((Player) (Object) this, canAlwaysEat);
            if (answer != null) return answer;
        }
        return original.call(food);
    }
}

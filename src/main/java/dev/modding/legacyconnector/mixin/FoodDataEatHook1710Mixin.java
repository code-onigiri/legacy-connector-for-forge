package dev.modding.legacyconnector.mixin;

import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesFood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesFood.FOOD_ADDED}): 1.7.10's FoodStats.addStats(food, saturation modifier), where every food was added,
 * asked a hook first and added nothing on true. Both 1.21.1 forms of {@code eat} are that method (a food component's saturation is food x modifier x 2).
 */
@CoremodHook
@Mixin(FoodData.class)
public abstract class FoodDataEatHook1710Mixin {
    @Inject(method = "eat(IF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodFoodAdded(int food, float modifier, CallbackInfo ci) {
        if (CoremodSitesFood.FOOD_ADDED.listed() && CoremodSitesFood.added(this, food, modifier)) ci.cancel();
    }
}

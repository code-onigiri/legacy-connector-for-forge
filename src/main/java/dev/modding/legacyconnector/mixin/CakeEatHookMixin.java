package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesFood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesFood.CAKE}): 1.7.10's BlockCake.eatCake fed the player 2 food at 0.1 saturation, which a coremod replaced
 * by a hook that feeds them itself (with the cake's food values as its API gives them). 1.21.1's CakeBlock.eat feeds the same 2 at 0.1.
 */
@CoremodHook
@Mixin(CakeBlock.class)
public abstract class CakeEatHookMixin {
    @WrapOperation(method = "eat", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(IF)V"), require = 0)
    private static void legacyconnector$coremodCakeEaten(FoodData data, int food, float modifier, Operation<Void> original,
            @Local(argsOnly = true) LevelAccessor level, @Local(argsOnly = true) BlockState state, @Local(argsOnly = true) Player player) {
        if (CoremodSitesFood.CAKE.listed() && CoremodSitesFood.cake(level, state, player)) return;
        original.call(data, food, modifier);
    }
}

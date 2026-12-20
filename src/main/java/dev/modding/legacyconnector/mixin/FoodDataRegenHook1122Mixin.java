package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.NATURAL_REGENERATION}): 1.12.2 coremods answer the naturalRegeneration rule for a player in {@code FoodStats.onUpdate}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(FoodData.class)
public abstract class FoodDataRegenHook1122Mixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"), require = 0)
    private boolean legacyconnector$coremodNaturalRegeneration(GameRules rules, GameRules.Key<GameRules.BooleanValue> key, Operation<Boolean> original,
            @Local(argsOnly = true) Player player) {
        boolean value = original.call(rules, key);
        return CoremodSitesMore1122.NATURAL_REGENERATION.listed() && key == GameRules.RULE_NATURAL_REGENERATION ? CoremodSitesMore1122.naturalRegeneration(player, value) : value;
    }
}

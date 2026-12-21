package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesFood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesFood.FOOD_VALUES/FOOD_EATEN/PEACEFUL_REGEN}): 1.7.10 fed a player through FoodStats.addStats(food
 * item, stack), which a hunger coremod patched to ask for the food values and to tell what was gained; 1.21.1 feeds through Player.eat, where the food's
 * legacy view (vanilla foods are legacy ItemFoods too) takes that way. The peaceful heal's 1 health came from a hook as well.
 */
@CoremodHook
@Mixin(Player.class)
public abstract class PlayerFoodHook1710Mixin {
    @WrapOperation(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/item/Item;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V", remap = false), require = 0)
    private void legacyconnector$coremodFoodEaten(FoodData data, net.minecraft.world.item.Item item, ItemStack stack, net.minecraft.world.entity.LivingEntity entity, Operation<Void> original) {
        if (CoremodSitesFood.FOOD_VALUES.listed() || CoremodSitesFood.FOOD_EATEN.listed()) {
            if (CoremodSitesFood.eatenModern((Player) (Object) this, stack, () -> original.call(data, item, stack, entity))) return;
        }
        original.call(data, item, stack, entity);
    }

    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V", ordinal = 0), require = 0)
    private void legacyconnector$coremodPeacefulHeal(Player player, float amount, Operation<Void> original) {
        if (!CoremodSitesFood.PEACEFUL_REGEN.listed()) {
            original.call(player, amount);
            return;
        }
        Float health = CoremodSitesFood.peacefulHeal(player, amount);
        if (health != null) original.call(player, health);
    }
}

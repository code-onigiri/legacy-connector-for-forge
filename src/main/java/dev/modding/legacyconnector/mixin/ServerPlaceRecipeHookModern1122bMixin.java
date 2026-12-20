package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.RECIPE_SLOT}): 1.12.2 coremods find the inventory slot the recipe book takes an
 * ingredient from ({@code ServerRecipeBookHelper}, 1.21's {@code ServerPlaceRecipe.moveItemToGrid}). A no-op without such a hook.
 */
@CoremodHook
@Mixin(ServerPlaceRecipe.class)
public abstract class ServerPlaceRecipeHookModern1122bMixin {
    @WrapOperation(method = "moveItemToGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;findSlotMatchingUnusedItem(Lnet/minecraft/world/item/ItemStack;)I"), require = 0)
    private int legacyconnector$coremodModernRecipeSlot(Inventory instance, ItemStack stack, Operation<Integer> original) {
        if (CoremodSitesModern1122b.RECIPE_SLOT.listed()) {
            int slot = CoremodSitesModern1122b.recipeSlot(instance, stack);
            if (slot != Integer.MIN_VALUE) return slot;
        }
        return original.call(instance, stack);
    }
}

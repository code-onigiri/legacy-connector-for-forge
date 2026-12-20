package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook site (generic, {@code CoremodSites1122.SMELT_RESULT}): 1.12.2 coremods put a hook after {@code TileEntityFurnace.smeltItem} looked up the
 * recipe's result; the hook answers the stack the furnace makes. A no-op without such a hook.
 */
@CoremodHook
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceResultHookMixin {
    @WrapOperation(method = "burn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Recipe;assemble(Lnet/minecraft/world/Container;Lnet/minecraft/core/RegistryAccess;)"
                    + "Lnet/minecraft/world/item/ItemStack;"), require = 0)
    private static ItemStack legacyconnector$coremodSmeltResult(Recipe<?> recipe, Container input, RegistryAccess registries,
            Operation<ItemStack> original) {
        ItemStack result = original.call(recipe, input, registries);
        return CoremodSites1122.SMELT_RESULT.listed() ? CoremodSites1122.smeltResult(input.getItem(0), result) : result;
    }
}

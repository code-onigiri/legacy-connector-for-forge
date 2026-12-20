package dev.modding.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/**
 * A custom legacy recipe that leaves items in the grid beyond its ingredients' container items. 1.7.10's {@code IRecipe} had no way to say
 * so (mods gave the item back from an {@code ItemCraftedEvent}, which automated crafting never posts); a port fix adds this interface to
 * such a recipe, and {@link LegacyCraftingRecipe} uses it for the modern recipe's remaining items.
 */
public interface LegacyRecipeRemainder {
    /** One entry per grid slot of {@code grid}; null leaves the slot's usual remainder (its container item). */
    ItemStack[] mcc$remainingItems(InventoryCrafting grid);
}

package legacyconnector.v1_12_2.mezz.jei.api;

import com.google.common.collect.ImmutableList;

/** JEI 2 and 3 (Minecraft 1.8.9 to 1.10.2) API: the items of the list. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IItemRegistry {
    ImmutableList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getItemList();
    ImmutableList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getFuels();
    ImmutableList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getPotionIngredients();
    String getModNameForItem(legacyconnector.v1_12_2.net.minecraft.item.Item item);
    ImmutableList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getItemListForModId(String modId);
}

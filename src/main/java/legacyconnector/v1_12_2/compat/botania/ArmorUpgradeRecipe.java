package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemArmor;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraftforge.oredict.ShapedOreRecipe;

/** 1.12.2's armor upgrade: the result keeps the enchantments and data of the armor put in. */
public class ArmorUpgradeRecipe extends ShapedOreRecipe {
    public ArmorUpgradeRecipe(ItemStack result, Object... recipe) {
        super(null, result, recipe);
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inventory) {
        ItemStack out = super.getCraftingResult(inventory);
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack s = inventory.getStackInSlot(i);
            if (s.isEmpty() || !(s.getItem() instanceof ItemArmor) || !s.hasTagCompound()) continue;
            out.setTagCompound(s.getTagCompound().copy());
            break;
        }
        return out;
    }
}

package legacyconnector.v1_12_2.mezz.jei.plugins.vanilla.ingredients.item;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** JEI 4's item renderer: the stack with its count and damage bar at a point of the screen (mods draw item grids of their own with it). */
public class ItemStackRenderer implements legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<ItemStack> {
    @Override
    public void render(Minecraft minecraft, int xPosition, int yPosition, ItemStack ingredient) {
        dev.modding.legacyconnector.compat.jei.Jei1122Renderers.item(xPosition, yPosition, ingredient);
    }

    @Override
    public List<String> getTooltip(Minecraft minecraft, ItemStack ingredient, legacyconnector.v1_12_2.net.minecraft.client.util.ITooltipFlag tooltipFlag) {
        return ingredient == null ? List.of() : ingredient.getTooltip(Minecraft.mcc$get$player(minecraft), tooltipFlag);
    }
}

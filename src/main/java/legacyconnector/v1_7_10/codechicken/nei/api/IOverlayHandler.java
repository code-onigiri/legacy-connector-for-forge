package legacyconnector.v1_7_10.codechicken.nei.api;

import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import legacyconnector.v1_7_10.codechicken.nei.recipe.IRecipeHandler;

/** Moves a recipe's ingredients into the GUI it was looked up from (JEI's transfer button asks it, {@code compat.jei.NeiTransfer}). */
public interface IOverlayHandler {
    /** @param shift whether as many as fit are moved, not the ingredients of one craft */
    default void overlayRecipe(GuiContainer firstGui, IRecipeHandler recipe, int recipeIndex, boolean shift) {
    }
}

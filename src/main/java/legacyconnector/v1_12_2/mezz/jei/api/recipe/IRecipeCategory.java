package legacyconnector.v1_12_2.mezz.jei.api.recipe;

/** JEI 4 (Minecraft 1.12.2) API: a recipe category. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IRecipeCategory<T extends IRecipeWrapper> {
    String getUid();
    String getTitle();
    /** Since JEI 4.5: the categories of plugins for Minecraft 1.8.9 to 1.11.2 do not have it. */
    default String getModName() {
        return "";
    }
    legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable getBackground();
    default legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable getIcon() {
        return null;
    }
    /** JEI 2 and 3: drawn after {@link #drawExtras}. */
    default void drawAnimations(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft) {}
    default void drawExtras(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft) {}
    /** JEI 2 and 3: the ingredients are the wrapper's ({@link IRecipeWrapper#getInputs}). */
    default void setRecipe(legacyconnector.v1_12_2.mezz.jei.api.gui.IRecipeLayout recipeLayout, T recipeWrapper) {}
    default void setRecipe(legacyconnector.v1_12_2.mezz.jei.api.gui.IRecipeLayout recipeLayout, T recipeWrapper, legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
        setRecipe(recipeLayout, recipeWrapper);
    }
    default java.util.List<String> getTooltipStrings(int mouseX, int mouseY) {
        return java.util.Collections.emptyList();
    }
}

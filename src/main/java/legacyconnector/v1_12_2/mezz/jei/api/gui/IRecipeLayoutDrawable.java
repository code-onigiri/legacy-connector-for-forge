package legacyconnector.v1_12_2.mezz.jei.api.gui;

/**
 * JEI 4 API: a recipe layout a mod draws on its own screen ({@code IRecipeRegistry.createRecipeLayoutDrawable}). Legacy plugins run on the
 * modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge, where it is the modern JEI's own recipe layout drawable.
 */
public interface IRecipeLayoutDrawable extends IRecipeLayout {
    void setPosition(int posX, int posY);

    void drawRecipe(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY);

    void drawOverlays(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY);

    boolean isMouseOver(int mouseX, int mouseY);

    Object getIngredientUnderMouse(int mouseX, int mouseY);

    /** JEI 4.5's single draw: the recipe, then its overlays (tooltips, highlights). */
    default void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY) {
        drawRecipe(minecraft, mouseX, mouseY);
        drawOverlays(minecraft, mouseX, mouseY);
    }
}

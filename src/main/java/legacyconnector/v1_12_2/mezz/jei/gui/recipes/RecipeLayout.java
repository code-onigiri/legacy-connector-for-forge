package legacyconnector.v1_12_2.mezz.jei.gui.recipes;

/**
 * JEI 4's recipe layout class, which plugins cast their {@code IRecipeLayout} to for its screen position ({@link #getPosX}, {@link #getPosY}:
 * EnderIO places 3D scenes by it). Every layout the bridge hands a category is one of these; its position is the recipe's on the screen,
 * and a category that read it lays the recipe out again when the recipe is drawn somewhere else ({@code Jei1122Bridge.Category.draw}).
 */
public abstract class RecipeLayout implements legacyconnector.v1_12_2.mezz.jei.api.gui.IRecipeLayoutDrawable {
    protected int posX;
    protected int posY;
    private boolean mcc$positionRead;

    public int getPosX() {
        mcc$positionRead = true;
        return posX;
    }

    public int getPosY() {
        mcc$positionRead = true;
        return posY;
    }

    /** Whether the category read the position while laying the recipe out. */
    public boolean mcc$positionRead() {
        return mcc$positionRead;
    }

    @Override
    public void setPosition(int posX, int posY) {
        this.posX = posX;
        this.posY = posY;
    }

    @Override
    public void drawRecipe(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY) {
    }

    @Override
    public void drawOverlays(legacyconnector.v1_12_2.net.minecraft.client.Minecraft minecraft, int mouseX, int mouseY) {
    }

    @Override
    public boolean isMouseOver(int mouseX, int mouseY) {
        return false;
    }

    @Override
    public Object getIngredientUnderMouse(int mouseX, int mouseY) {
        return null;
    }
}

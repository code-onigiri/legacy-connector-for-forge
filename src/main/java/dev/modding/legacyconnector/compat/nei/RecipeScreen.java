package dev.modding.legacyconnector.compat.nei;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.lib.gui.GuiDraw;
import legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager;
import legacyconnector.v1_7_10.codechicken.nei.recipe.GuiRecipe;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;

/**
 * The stand-in for NEI's recipe screen that a handler gets in {@code handleTooltip(gui, tip, recipe)}, {@code keyTyped} and
 * {@code mouseClicked}: JEI draws the recipe, so this holds the
 * recipe's own frame. The screen is as wide and high as its GUI (no margin, so {@code (width - xSize) / 2} is 0 as the 1.4.7 / 1.5.2 handlers
 * compute their screen offset), the recipe's origin is NEI's (5, 16), and {@code manager.getMousePosition()} is the mouse in that frame:
 * the position JEI reports inside the recipe plus the origin. The static {@code GuiDraw.getMousePosition()} uses the same
 * frame while the handler runs.
 */
public final class RecipeScreen extends GuiRecipe {
    private final int perPage;

    public RecipeScreen(TemplateRecipeHandler handler, int recipe, int recipeX, int recipeY) {
        super();
        this.xSize = 176;
        this.ySize = 166;
        this.width = 176;
        this.height = 166;
        int count;
        try {
            count = Math.max(1, handler.recipiesPerPage());
        } catch (RuntimeException | LinkageError e) {
            count = 1;
        }
        this.perPage = count;
        Point origin = getRecipePosition(recipe);
        this.mcc$manager = GuiContainerManager.withMouse(this, new Point(recipeX + origin.x, recipeY + origin.y));
        this.currenthandlers.add(handler);
    }

    @Override
    public Point getRecipePosition(int recipe) {
        return new Point(5, 16 + (recipe < 0 ? 0 : recipe % perPage) * 65);
    }

    public List<String> getTooltip(TemplateRecipeHandler handler, int recipe) {
        return GuiDraw.mcc$withMousePosition(mcc$manager.getMousePosition(),
                () -> handler.handleTooltip(this, new ArrayList<>(), recipe));
    }

    /** NEI's recipe screen passed a key to the handler of the recipe under the mouse ({@code keyTyped(gui, char, key, recipe)}). */
    public boolean keyTyped(TemplateRecipeHandler handler, char c, int key, int recipe) {
        return GuiDraw.mcc$withMousePosition(mcc$manager.getMousePosition(), () -> handler.keyTyped(this, c, key, recipe));
    }

    /** NEI's recipe screen passed a click to the handler of the recipe under the mouse ({@code mouseClicked(gui, button, recipe)}). */
    public boolean mouseClicked(TemplateRecipeHandler handler, int button, int recipe) {
        return GuiDraw.mcc$withMousePosition(mcc$manager.getMousePosition(), () -> handler.mouseClicked(this, button, recipe));
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
    }
}

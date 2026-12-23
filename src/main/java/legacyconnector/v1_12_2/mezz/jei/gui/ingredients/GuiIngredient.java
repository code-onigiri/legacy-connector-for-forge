package legacyconnector.v1_12_2.mezz.jei.gui.ingredients;

import java.util.ArrayList;
import java.util.List;

/** JEI 4's (1.12.2) slot of a recipe layout: its place, whether it is an input, and the ingredients it cycles through. */
public class GuiIngredient<T> implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredient<T> {
    private final int slotIndex;
    private final boolean input;
    private final int xPosition;
    private final int yPosition;
    private final int width;
    private final int height;
    private final List<T> allIngredients = new ArrayList<>();
    private legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable background;

    public GuiIngredient(int slotIndex, boolean input, int xPosition, int yPosition, int width, int height) {
        this.slotIndex = slotIndex;
        this.input = input;
        this.xPosition = xPosition;
        this.yPosition = yPosition;
        this.width = width;
        this.height = height;
    }

    public void set(List<T> ingredients) {
        allIngredients.clear();
        if (ingredients != null) for (T t : ingredients) if (t != null) allIngredients.add(t);
    }

    public void setBackground(legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable background) {
        this.background = background;
    }

    @Override
    public List<T> getAllIngredients() {
        return allIngredients;
    }

    @Override
    public T getDisplayedIngredient() {
        return allIngredients.isEmpty() ? null : allIngredients.get(0);
    }

    @Override
    public boolean isInput() {
        return input;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public int getX() {
        return xPosition;
    }

    public int getY() {
        return yPosition;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}

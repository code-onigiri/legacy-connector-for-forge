package legacyconnector.v1_12_2.mezz.jei.gui.ingredients;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/**
 * JEI 4's (1.12.2) item slots of a recipe layout. Plugins with their own recipe transfer handler build one to hold the inputs they match
 * against the open container ({@code StackHelper.getMatchingItems}).
 */
public class GuiItemStackGroup implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiItemStackGroup {
    private final Map<Integer, GuiIngredient<ItemStack>> guiIngredients = new TreeMap<>();
    private final List<legacyconnector.v1_12_2.mezz.jei.api.gui.ITooltipCallback<ItemStack>> tooltipCallbacks = new ArrayList<>();
    private final int cycleOffset;
    private legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<ItemStack> focus;

    public GuiItemStackGroup(legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<ItemStack> focus, int cycleOffset) {
        this.focus = focus;
        this.cycleOffset = cycleOffset;
    }

    @Override
    public void init(int slotIndex, boolean input, int xPosition, int yPosition) {
        guiIngredients.put(slotIndex, new GuiIngredient<>(slotIndex, input, xPosition, yPosition, 18, 18));
    }

    @Override
    public void init(int slotIndex, boolean input, legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<ItemStack> renderer, int xPosition, int yPosition,
            int width, int height, int xPadding, int yPadding) {
        guiIngredients.put(slotIndex, new GuiIngredient<>(slotIndex, input, xPosition, yPosition, width, height));
    }

    /** JEI 4 filled the input slots with the recipe's inputs and the output slots with its outputs, each in slot order. */
    @Override
    public void set(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
        if (ingredients == null) return;
        List<List<ItemStack>> inputs = ingredients.getInputs(ItemStack.class);
        List<List<ItemStack>> outputs = ingredients.getOutputs(ItemStack.class);
        int i = 0, o = 0;
        for (var e : guiIngredients.entrySet()) {
            if (e.getValue().isInput()) {
                if (inputs != null && i < inputs.size()) e.getValue().set(inputs.get(i));
                i++;
            } else {
                if (outputs != null && o < outputs.size()) e.getValue().set(outputs.get(o));
                o++;
            }
        }
    }

    @Override
    public void set(int slotIndex, List<ItemStack> itemStacks) {
        var slot = guiIngredients.get(slotIndex);
        if (slot != null) slot.set(itemStacks);
    }

    @Override
    public void set(int slotIndex, ItemStack itemStack) {
        set(slotIndex, itemStack == null ? List.of() : java.util.Collections.singletonList(itemStack));
    }

    @Override
    public void setBackground(int slotIndex, legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable background) {
        var slot = guiIngredients.get(slotIndex);
        if (slot != null) slot.setBackground(background);
    }

    @Override
    public void addTooltipCallback(legacyconnector.v1_12_2.mezz.jei.api.gui.ITooltipCallback<ItemStack> tooltipCallback) {
        if (tooltipCallback != null) tooltipCallbacks.add(tooltipCallback);
    }

    @Override
    public Map<Integer, GuiIngredient<ItemStack>> getGuiIngredients() {
        return guiIngredients;
    }

    @Override
    public void setOverrideDisplayFocus(legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<ItemStack> focus) {
        this.focus = focus;
    }
}

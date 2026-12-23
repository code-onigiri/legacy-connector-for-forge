package legacyconnector.v1_12_2.mezz.jei.plugins.vanilla.furnace;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** JEI 4's smelting recipe: shown as a modern smelting recipe (added at registration or at runtime with {@code IRecipeRegistry.addRecipe}). */
public class SmeltingRecipe implements legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeWrapper {
    private final List<List<ItemStack>> inputs;
    private final ItemStack output;

    public SmeltingRecipe(List<ItemStack> inputs, ItemStack output) {
        this.inputs = List.of(inputs == null ? List.of() : List.copyOf(inputs));
        this.output = output;
    }

    @Override
    public void getIngredients(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
        ingredients.setInputLists(ItemStack.class, inputs);
        ingredients.setOutput(ItemStack.class, output);
    }

    public List<List<ItemStack>> getInputs() {
        return inputs;
    }

    public List<ItemStack> getOutputs() {
        return List.of(output);
    }
}

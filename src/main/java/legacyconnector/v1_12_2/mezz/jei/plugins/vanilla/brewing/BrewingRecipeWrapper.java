package legacyconnector.v1_12_2.mezz.jei.plugins.vanilla.brewing;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** JEI 4's brewing recipe: shown as a modern brewing recipe (added at registration or at runtime with {@code IRecipeRegistry.addRecipe}). */
public class BrewingRecipeWrapper implements legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeWrapper {
    private final List<ItemStack> ingredients;
    private final ItemStack potionInput;
    private final ItemStack potionOutput;
    private final int brewingSteps;

    public BrewingRecipeWrapper(List<ItemStack> ingredients, ItemStack potionInput, ItemStack potionOutput, int brewingSteps) {
        this.ingredients = ingredients == null ? List.of() : List.copyOf(ingredients);
        this.potionInput = potionInput;
        this.potionOutput = potionOutput;
        this.brewingSteps = brewingSteps;
    }

    @Override
    public void getIngredients(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
        List<List<ItemStack>> inputs = new ArrayList<>();
        inputs.add(List.of(potionInput, potionInput, potionInput));
        inputs.add(this.ingredients);
        ingredients.setInputLists(ItemStack.class, inputs);
        ingredients.setOutput(ItemStack.class, potionOutput);
    }

    public List<ItemStack> getIngredients() {
        return ingredients;
    }

    public ItemStack getPotionInput() {
        return potionInput;
    }

    public ItemStack getPotionOutput() {
        return potionOutput;
    }

    public int getBrewingSteps() {
        return brewingSteps;
    }
}

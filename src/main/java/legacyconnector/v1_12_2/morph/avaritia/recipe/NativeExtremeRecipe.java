package legacyconnector.v1_12_2.morph.avaritia.recipe;

import legacyconnector.v1_12_2.morph.avaritia.recipe.extreme.IExtremeRecipe;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;
import net.minecraft.world.item.crafting.Recipe;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

final class NativeExtremeRecipe extends IForgeRegistryEntry.Impl<IExtremeRecipe> implements IExtremeRecipe {
    private final Recipe<?> recipe;

    NativeExtremeRecipe(ResourceLocation name, Recipe<?> recipe) {
        this.recipe = recipe;
        setRegistryName(name);
    }

    @Override public boolean matches(InventoryCrafting inv, World world) {
        return false;
    }

    @Override public ItemStack getCraftingResult(InventoryCrafting inventory) {
        return getRecipeOutput();
    }

    @Override public ItemStack getRecipeOutput() {
        var level = AvaritiaRecipeManager.currentLevel();
        return level == null ? ItemStack.EMPTY : Stacks1122.fromModern(recipe.getResultItem(level.registryAccess()));
    }

    @Override public boolean canFit(int width, int height) { return recipe.canCraftInDimensions(width, height); }
    @Override public boolean isShapedRecipe() { return recipe.getClass().getSimpleName().contains("Shaped"); }
    @Override public int getWidth() {
        try {
            var m = recipe.getClass().getMethod("getWidth");
            if (m.invoke(recipe) instanceof Integer w) return w;
        } catch (Throwable ignored) {}
        return IExtremeRecipe.super.getWidth();
    }
    @Override public int getHeight() {
        try {
            var m = recipe.getClass().getMethod("getHeight");
            if (m.invoke(recipe) instanceof Integer h) return h;
        } catch (Throwable ignored) {}
        return IExtremeRecipe.super.getHeight();
    }

    @Override public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        for (var ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) ingredients.add(Ingredient.EMPTY);
            else ingredients.add(new Ingredient(java.util.Arrays.stream(ingredient.getItems())
                    .map(Stacks1122::fromModern).toArray(ItemStack[]::new)) {
                @Override public boolean apply(ItemStack stack) { return ingredient.test(Stacks1122.toModern(stack)); }
            });
        }
        return ingredients;
    }
}

package dev.modding.legacyconnector.v1_7_10.adapter;

import com.mojang.serialization.JsonOps;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.ShapedRecipes;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.ShapelessRecipes;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.ShapedOreRecipe;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.ShapelessOreRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.crafting.Ingredient;
import dev.modding.legacyconnector.v1_7_10.bridge.RecipeBridge;

/**
 * The inputs of a custom legacy crafting recipe, as modern ingredients, for what reads a recipe's ingredients (recipe script filters such as
 * {@code remove({input: ...})}, recipe viewers' lookups). Matching stays the legacy recipe's own: this is the list of what it takes, not a rule.
 * The standard recipe classes keep their inputs in known fields; a mod's own class (IC2's AdvRecipe, Blood Orb recipes, ...) keeps them in an
 * array or list field of its own, read here. A class that computes its inputs (armor dyes, map cloning) has none to list, as in 1.7.10.
 */
final class LegacyRecipeInputs {
    private LegacyRecipeInputs() {}

    static NonNullList<Ingredient> of(IRecipe recipe) {
        NonNullList<Ingredient> out = NonNullList.create();
        if (recipe == null) return out;
        try {
            for (Object input : inputs(recipe)) {
                Ingredient ingredient = ingredient(input);
                if (ingredient != null && !ingredient.isEmpty()) out.add(ingredient);
            }
        } catch (RuntimeException | LinkageError e) {
            LegacyCraftingRecipe.failed(e);
        }
        return out;
    }

    static List<Object> inputs(IRecipe recipe) {
        if (recipe instanceof ShapedOreRecipe shaped) return Arrays.asList(shaped.getInput());
        if (recipe instanceof ShapelessOreRecipe shapeless) return new ArrayList<>(shapeless.getInput());
        if (recipe instanceof ShapedRecipes shaped) return Arrays.asList((Object[]) shaped.recipeItems);
        if (recipe instanceof ShapelessRecipes shapeless) return new ArrayList<Object>(shapeless.recipeItems);
        List<Object> found = new ArrayList<>();
        // a mod's own recipe class: the arrays and lists of ingredients it declares (the layer's shim classes above it hold none)
        for (Class<?> c = recipe.getClass(); c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !holdsMany(f.getType()) || isOutput(f.getName())) continue;
                Object value;
                try {
                    f.setAccessible(true);
                    value = f.get(recipe);
                } catch (RuntimeException | IllegalAccessException e) {
                    continue;
                }
                if (value instanceof Object[] array) found.addAll(Arrays.asList(array));
                else if (value instanceof Collection<?> list) found.addAll(list);
            }
        }
        return found;
    }

    private static boolean holdsMany(Class<?> type) {
        return (type.isArray() && !type.getComponentType().isPrimitive()) || Collection.class.isAssignableFrom(type);
    }

    private static boolean isOutput(String field) {
        String n = field.toLowerCase(Locale.ROOT);
        return n.contains("output") || n.contains("result") || n.contains("product");
    }

    private static Ingredient ingredient(Object input) {
        if (input == null) return null;
        var json = RecipeBridge.ingredientJson(input);
        if (json == null) return null;
        try { return Ingredient.fromJson(json); } catch (RuntimeException e) { return null; }
    }
}

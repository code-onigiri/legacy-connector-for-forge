package legacyconnector.v1_12_2.mezz.jei.startup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/**
 * JEI 4's (1.12.2) stack helper: the one {@code IJeiHelpers.getStackHelper()} hands out and plugins cast to, and the one recipe transfer
 * handlers of their own construct or take from {@code Internal.getStackHelper()} to match a recipe's inputs against the open container.
 */
public class StackHelper implements legacyconnector.v1_12_2.mezz.jei.api.recipe.IStackHelper {
    public StackHelper() {
    }

    /** JEI 4 read subtypes through the registry; the layer's stacks carry their subtype in the item and metadata already. */
    public StackHelper(legacyconnector.v1_12_2.mezz.jei.api.ISubtypeRegistry subtypeRegistry) {
    }

    /** What {@link #getMatchingItems} found: input number (among the recipe's inputs, in slot order) to container slot, and the slots it could not fill. */
    public static class MatchingItemsResult {
        public final Map<Integer, Integer> matchingItems = new HashMap<>();
        public final List<Integer> missingItems = new ArrayList<>();
    }

    /**
     * JEI 4: takes one matching stack out of {@code availableItemStacks} (container slot to stack, consumed as matched) for every input
     * ingredient of the recipe, in slot order. A match is recorded under the input's number among the inputs, a missing one under its slot.
     */
    public MatchingItemsResult getMatchingItems(Map<Integer, ItemStack> availableItemStacks,
            Map<Integer, ? extends legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredient<ItemStack>> ingredientsMap) {
        MatchingItemsResult result = new MatchingItemsResult();
        int recipeSlotNumber = -1;
        for (Integer key : new TreeSet<>(ingredientsMap.keySet())) {
            var ingredient = ingredientsMap.get(key);
            if (ingredient == null || !ingredient.isInput()) continue;
            recipeSlotNumber++;
            List<ItemStack> required = ingredient.getAllIngredients();
            if (required == null || required.isEmpty()) continue;
            Integer matching = containsAnyStackIndexed(availableItemStacks, required);
            if (matching == null) {
                result.missingItems.add(key);
            } else {
                ItemStack stack = availableItemStacks.get(matching);
                stack.shrink(1);
                if (stack.isEmpty()) availableItemStacks.remove(matching);
                result.matchingItems.put(recipeSlotNumber, matching);
            }
        }
        return result;
    }

    /** The key of the first available stack equivalent to one of the required stacks (required stacks in order). */
    public Integer containsAnyStackIndexed(Map<Integer, ItemStack> available, Iterable<ItemStack> required) {
        for (ItemStack r : required) {
            if (r == null || r.isEmpty()) continue;
            for (var e : available.entrySet()) if (e.getValue() != null && !e.getValue().isEmpty() && isEquivalent(e.getValue(), r)) return e.getKey();
        }
        return null;
    }

    @Override
    public ItemStack containsAnyStack(Iterable<ItemStack> lhs, Iterable<ItemStack> rhs) {
        if (lhs == null || rhs == null) return null;
        for (var l : lhs) {
            if (l == null || l.isEmpty()) continue;
            for (var r : rhs) if (r != null && !r.isEmpty() && isEquivalent(l, r)) return l;
        }
        return null;
    }

    @Override
    public List<ItemStack> getSubtypes(ItemStack stack) {
        List<ItemStack> out = new ArrayList<>();
        if (stack != null && !stack.isEmpty()) out.add(stack);
        return out;
    }

    @Override
    public List<ItemStack> getAllSubtypes(Iterable<?> stacks) {
        List<ItemStack> out = new ArrayList<>();
        if (stacks != null) for (Object o : stacks) out.addAll(toItemStackList(o));
        return out;
    }

    @Override
    public List<List<ItemStack>> expandRecipeItemStackInputs(List<?> inputs) {
        List<List<ItemStack>> out = new ArrayList<>();
        if (inputs != null) for (Object o : inputs) out.add(toItemStackList(o));
        return out;
    }

    @Override
    public List<ItemStack> toItemStackList(Object o) {
        List<ItemStack> out = new ArrayList<>();
        if (o instanceof ItemStack s) {
            if (!s.isEmpty()) out.add(s);
        } else if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient i) {
            for (var s : i.getMatchingStacks()) if (s != null && !s.isEmpty()) out.add(s);
        } else if (o instanceof String ore) {
            out.addAll(legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary.getOres(ore));
        } else if (o instanceof Iterable<?> it) {
            for (Object e : it) out.addAll(toItemStackList(e));
        } else if (o instanceof Object[] array) {
            for (Object e : array) out.addAll(toItemStackList(e));
        }
        return out;
    }

    @Override
    public boolean isEquivalent(ItemStack a, ItemStack b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    @Override
    public String getUniqueIdentifierForStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        var name = stack.getItem().getRegistryName();
        return (name == null ? "" : name.toString()) + ":" + stack.getMetadata();
    }
}

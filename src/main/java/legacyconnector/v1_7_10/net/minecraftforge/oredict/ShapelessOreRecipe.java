package legacyconnector.v1_7_10.net.minecraftforge.oredict;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** Shapeless counterpart of {@link ShapedOreRecipe}; translated to {@code minecraft:crafting_shapeless}. */
public class ShapelessOreRecipe implements IRecipe {
    private ItemStack output; // not final, as in Forge: mods' accessors set it
    public final Object[] mcc$args;

    // Forge's private field, read reflectively by recipe viewers.
    private final java.util.ArrayList<Object> input = new java.util.ArrayList<>();

    public ShapelessOreRecipe(Block result, Object... recipe) {
        this(new ItemStack(result), recipe);
    }

    public ShapelessOreRecipe(Item result, Object... recipe) {
        this(new ItemStack(result), recipe);
    }

    public ShapelessOreRecipe(ItemStack result, Object... recipe) {
        this.output = result.copy();
        this.mcc$args = recipe;
        for (Object o : recipe) {
            if (o instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b) input.add(new ItemStack(b, 1, 32767));
            else if (o instanceof Item it) input.add(new ItemStack(it, 1, 32767));
            else input.add(OreDictionary.mcc$ingredient(o));
        }
    }

    /**
     * Forge handed out its own list, and mods add and remove ingredients in it (Avaritia's catalyst, whose singularities Eternal Singularity
     * takes over). Ore names are resolved for each caller, so the list is a copy that becomes the recipe's own once it is changed.
     */
    public java.util.ArrayList<Object> getInput() {
        java.util.ArrayList<Object> changed = mcc$changed;
        if (changed != null) return changed;
        java.util.ArrayList<Object> resolved = new java.util.ArrayList<>(input.size());
        for (Object o : input) resolved.add(o instanceof String name ? OreDictionary.getOres(name) : o);
        return new Ingredients(resolved);
    }

    private Ingredients mcc$changed;

    /**
     * The ingredients as they are now, ore names as names: what the recipe is translated from. A subclass that hands this class none and keeps
     * its own answers with {@link #getInput()} (GT New Horizons' core mod registers over a thousand recipes that way).
     */
    public java.util.List<Object> mcc$ingredients() {
        java.util.List<Object> current = mcc$changed;
        if (current == null && mcc$args.length == 0) current = getInput();
        if (current == null) return java.util.Arrays.asList(mcc$args);
        java.util.List<Object> out = new java.util.ArrayList<>(current.size());
        for (Object o : current) {
            String name = OreDictionary.oreNameOf(o);
            out.add(name != null ? name : o);
        }
        return out;
    }

    /** Every way to change it is overridden ({@code removeIf}, {@code replaceAll} and {@code sort} do not go through the others). */
    private final class Ingredients extends java.util.ArrayList<Object> {
        Ingredients(java.util.Collection<Object> resolved) {
            super(resolved);
        }

        private void changed() {
            mcc$changed = this;
            mcc$resolved = null;
        }

        @Override public boolean add(Object o) { changed(); return super.add(o); }
        @Override public void add(int index, Object o) { changed(); super.add(index, o); }
        @Override public boolean addAll(java.util.Collection<?> c) { changed(); return super.addAll(c); }
        @Override public boolean addAll(int index, java.util.Collection<?> c) { changed(); return super.addAll(index, c); }
        @Override public Object set(int index, Object o) { changed(); return super.set(index, o); }
        @Override public Object remove(int index) { changed(); return super.remove(index); }
        @Override public boolean remove(Object o) { changed(); return super.remove(o); }
        @Override public boolean removeAll(java.util.Collection<?> c) { changed(); return super.removeAll(c); }
        @Override public boolean retainAll(java.util.Collection<?> c) { changed(); return super.retainAll(c); }
        @Override public boolean removeIf(java.util.function.Predicate<? super Object> p) { changed(); return super.removeIf(p); }
        @Override public void replaceAll(java.util.function.UnaryOperator<Object> op) { changed(); super.replaceAll(op); }
        @Override public void sort(java.util.Comparator<? super Object> c) { changed(); super.sort(c); }
        @Override public void clear() { changed(); super.clear(); }
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        return output.copy();
    }

    @Override
    public int getRecipeSize() {
        return mcc$changed != null ? mcc$changed.size() : mcc$args.length;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return output;
    }

    private java.util.List<Object> mcc$resolved;
    private long mcc$resolvedAt = -1;

    /** {@link #getInput()} for matching, kept while the ore dictionary is unchanged (see {@link ShapedOreRecipe}). */
    private java.util.List<Object> mcc$resolved() {
        long stamp = OreDictionary.mcc$stamp();
        java.util.List<Object> list = mcc$resolved;
        if (list == null || mcc$resolvedAt != stamp) {
            list = new java.util.ArrayList<>(getInput());
            list.replaceAll(o -> OreDictionary.oreNameOf(o) != null ? OreDictionary.getOres(OreDictionary.oreNameOf(o)) : o);
            mcc$resolved = list;
            mcc$resolvedAt = stamp;
        }
        return list;
    }

    /** Forge's matching (see {@link ShapedOreRecipe#matches}): every non-empty slot must use up one distinct ingredient, none may be left over. */
    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        java.util.ArrayList<Object> required = new java.util.ArrayList<>(mcc$resolved());
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack slot = inv.getStackInSlot(i);
            if (slot == null) continue;
            boolean inRecipe = false;
            for (java.util.Iterator<Object> it = required.iterator(); it.hasNext();) {
                Object next = it.next();
                boolean match = false;
                if (next instanceof ItemStack want) match = OreDictionary.itemMatches(want, slot, false);
                else if (next instanceof java.util.List<?> options) {
                    for (Object o : options) {
                        if (o instanceof ItemStack item && OreDictionary.itemMatches(item, slot, false)) {
                            match = true;
                            break;
                        }
                    }
                }
                if (match) {
                    inRecipe = true;
                    it.remove();
                    break;
                }
            }
            if (!inRecipe) return false;
        }
        return required.isEmpty();
    }
}

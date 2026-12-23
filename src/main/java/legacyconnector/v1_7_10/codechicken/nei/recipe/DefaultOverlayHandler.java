package legacyconnector.v1_7_10.codechicken.nei.recipe;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.FastTransferManager;
import legacyconnector.v1_7_10.codechicken.nei.NEIServerUtils;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.api.IOverlayHandler;
import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import legacyconnector.v1_7_10.net.minecraft.inventory.Slot;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/**
 * NEI's recipe-to-crafting-grid transfer: empties the slots the recipe goes to, takes each ingredient from the player's own slots and puts one
 * craft (or as many as fit) into the slots that sit where the recipe draws it. Works by slot clicks, so the server's container decides.
 */
public class DefaultOverlayHandler implements IOverlayHandler {
    /** One ingredient of the recipe being moved and how many of it the inventory holds. */
    public static class DistributedIngred {
        public ItemStack stack;
        public int invAmount;
        public int distributed;
        public int numSlots;
        public int recipeAmount;

        public DistributedIngred(ItemStack item) {
            stack = item.copy();
        }
    }

    /** One permutation of an ingredient and the crafting slots it fills. */
    public static class IngredientDistribution {
        public DistributedIngred distrib;
        public ItemStack permutation;
        public Slot[] slots;

        public IngredientDistribution(DistributedIngred distrib, ItemStack permutation) {
            this.distrib = distrib;
            this.permutation = permutation;
        }
    }

    public final int offsetx;
    public final int offsety;

    public DefaultOverlayHandler() {
        this(5, 11);
    }

    public DefaultOverlayHandler(int x, int y) {
        this.offsetx = x;
        this.offsety = y;
    }

    @Override
    public void overlayRecipe(GuiContainer gui, IRecipeHandler recipe, int recipeIndex, boolean shift) {
        List<PositionedStack> ingredients = recipe.getIngredientStacks(recipeIndex);
        List<DistributedIngred> stacks = ingredientsIn(ingredients);
        Slot[][] targets = mapIngredSlots(gui, ingredients);
        if (!clear(gui, targets)) return;
        for (Object o : gui.inventorySlots.inventorySlots) {
            Slot slot = (Slot) o;
            if (!slot.getHasStack() || !canMoveFrom(slot, gui)) continue;
            DistributedIngred ingred = findIngred(stacks, slot.getStack());
            if (ingred != null) ingred.invAmount += ItemStack.mcc$get$stackSize(slot.getStack());
        }
        List<IngredientDistribution> chosen = choose(ingredients, stacks);
        if (chosen == null) return;
        for (int i = 0; i < chosen.size(); i++) {
            chosen.get(i).slots = targets[i];
            chosen.get(i).distrib.numSlots += targets[i].length;
        }
        int crafts = crafts(chosen);
        if (crafts > 0) move(gui, chosen, shift ? crafts : 1);
    }

    /** The different items the recipe's ingredients may be, each once. */
    static List<DistributedIngred> ingredientsIn(List<PositionedStack> ingredients) {
        List<DistributedIngred> list = new ArrayList<>();
        for (PositionedStack ingredient : ingredients) {
            for (ItemStack s : ingredient.items) {
                if (s == null || list.stream().anyMatch(d -> NEIServerUtils.areStacksSameTypeCrafting(d.stack, s))) continue;
                list.add(new DistributedIngred(s));
            }
        }
        return list;
    }

    /** For each ingredient the alternative of which the inventory has the most left per use, or null when it cannot fill the recipe. */
    List<IngredientDistribution> choose(List<PositionedStack> ingredients, List<DistributedIngred> stacks) {
        List<IngredientDistribution> chosen = new ArrayList<>();
        for (PositionedStack ingredient : ingredients) {
            DistributedIngred best = null;
            ItemStack bestStack = null;
            for (ItemStack s : ingredient.items) {
                DistributedIngred d = s == null ? null : findIngred(stacks, s);
                int size = s == null ? 0 : Math.max(1, ItemStack.mcc$get$stackSize(s));
                if (d == null || d.invAmount - d.distributed < size) continue;
                // compared as invAmount / (distributed + size), the crafts this choice would allow
                if (best == null || (long) d.invAmount * (best.distributed + Math.max(1, ItemStack.mcc$get$stackSize(bestStack)))
                        > (long) best.invAmount * (d.distributed + size)) {
                    best = d;
                    bestStack = s;
                }
            }
            if (best == null) return null;
            best.distributed += Math.max(1, ItemStack.mcc$get$stackSize(bestStack));
            chosen.add(new IngredientDistribution(best, bestStack));
        }
        return chosen;
    }

    /** How many crafts the inventory has the ingredients for, as far as they fit into the recipe's slots. */
    static int crafts(List<IngredientDistribution> chosen) {
        int crafts = Integer.MAX_VALUE;
        for (IngredientDistribution c : chosen) {
            if (c.slots.length == 0) return 0;
            crafts = Math.min(crafts, c.distrib.invAmount / c.distrib.distributed);
            int fits = 0;
            for (Slot slot : c.slots) fits += Math.min(slot.getSlotStackLimit(), c.permutation.getMaxStackSize());
            crafts = Math.min(crafts, fits / Math.max(1, ItemStack.mcc$get$stackSize(c.permutation)));
        }
        return crafts == Integer.MAX_VALUE ? 0 : crafts;
    }

    /** Shift-clicks what is in the target slots back to the inventory; false when a slot stays filled. */
    private static boolean clear(GuiContainer gui, Slot[][] targets) {
        for (Slot[] slots : targets) {
            for (Slot slot : slots) {
                if (!slot.getHasStack()) continue;
                FastTransferManager.clickSlot(gui, slot.slotNumber, 0, 1);
                if (slot.getHasStack()) return false;
            }
        }
        return true;
    }

    private void move(GuiContainer gui, List<IngredientDistribution> chosen, int crafts) {
        for (IngredientDistribution c : chosen) {
            int size = Math.max(1, ItemStack.mcc$get$stackSize(c.permutation));
            int needed = crafts * size;
            for (Slot target : c.slots) {
                int room = Math.min(target.getSlotStackLimit(), c.permutation.getMaxStackSize());
                for (Object o : gui.inventorySlots.inventorySlots) {
                    if (needed <= 0 || room <= 0) break;
                    Slot from = (Slot) o;
                    if (!from.getHasStack() || !canMoveFrom(from, gui) || isTarget(from, chosen)) continue;
                    ItemStack stack = from.getStack();
                    if (!NEIServerUtils.areStacksSameTypeCrafting(c.distrib.stack, stack)) continue;
                    // a slot takes only what stacks with what it already holds (the same tag)
                    if (target.getHasStack() && !NEIServerUtils.areStacksSameTypeCraftingWithNBT(target.getStack(), stack)) continue;
                    int held = ItemStack.mcc$get$stackSize(stack);
                    int put = Math.min(held, Math.min(needed, room));
                    FastTransferManager.clickSlot(gui, from.slotNumber);
                    if (put == held) FastTransferManager.clickSlot(gui, target.slotNumber);
                    else for (int i = 0; i < put; i++) FastTransferManager.clickSlot(gui, target.slotNumber, 1);
                    // what is left on the mouse goes back
                    if (Minecraft.mcc$get$thePlayer(Minecraft.getMinecraft()).inventory.getItemStack() != null) {
                        FastTransferManager.clickSlot(gui, from.slotNumber);
                    }
                    needed -= put;
                    room -= put;
                }
            }
        }
    }

    private static boolean isTarget(Slot slot, List<IngredientDistribution> chosen) {
        for (IngredientDistribution c : chosen) for (Slot target : c.slots) if (target == slot) return true;
        return false;
    }

    /** Whether items may be taken out of the slot to fill the grid: the player's own slots (a GUI with a chest beside its grid allows more). */
    public boolean canMoveFrom(Slot slot, GuiContainer gui) {
        return slot.inventory instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer;
    }

    /**
     * NEI: for each ingredient of the recipe the slots of the screen's container that sit where the ingredient is drawn (the recipe's origin
     * plus this handler's offset), so the ingredient can be moved there. Overridden by handlers of GUIs whose
     * grid lies elsewhere.
     */
    public Slot[][] mapIngredSlots(GuiContainer gui, List<PositionedStack> ingredients) {
        Slot[][] map = new Slot[ingredients.size()][];
        for (int i = 0; i < map.length; i++) {
            PositionedStack stack = ingredients.get(i);
            List<Slot> found = new ArrayList<>();
            if (gui != null && gui.inventorySlots != null) {
                for (Object o : gui.inventorySlots.inventorySlots) {
                    Slot slot = (Slot) o;
                    if (slot.xDisplayPosition == stack.relx + offsetx && slot.yDisplayPosition == stack.rely + offsety) found.add(slot);
                }
            }
            map[i] = found.toArray(new Slot[0]);
        }
        return map;
    }

    /** The entry of the list that holds the same item as the stack, or null. */
    public DistributedIngred findIngred(List<DistributedIngred> ingredients, ItemStack stack) {
        for (DistributedIngred ingred : ingredients) {
            if (NEIServerUtils.areStacksSameTypeCrafting(ingred.stack, stack)) return ingred;
        }
        return null;
    }

    public List<DistributedIngred> ingredientsOf(List<ItemStack> stacks) {
        List<DistributedIngred> list = new ArrayList<>();
        for (ItemStack s : stacks) if (findIngred(list, s) == null) list.add(new DistributedIngred(s));
        return list;
    }
}

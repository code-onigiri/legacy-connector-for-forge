package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Legacy crafting grids against the modern recipe book: vanilla's (and modern mods') recipes are data pack recipes that the legacy
 * {@code CraftingManager} registry does not hold, so a legacy container's grid also matches them here.
 */
public final class Crafting1122 {
    private Crafting1122() {}

    /** Implemented by the native crafting table menu. Player and automation grids are not workbenches. */
    public interface Workbench {
        InventoryCrafting legacyconnector$workbenchGrid();
    }

    private record Match(CraftingRecipe recipe, CraftingContainer container) {}

    private static final AbstractContainerMenu DUMMY_MENU = new AbstractContainerMenu(null, -1) {
        @Override public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int i) { return net.minecraft.world.item.ItemStack.EMPTY; }
        @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return false; }
    };

    private static Optional<Match> find(InventoryCrafting inv, World world) {
        var level = Inventories1122.level(world);
        if (level == null || inv == null) return Optional.empty();
        int w = inv.getWidth(), h = inv.getHeight();
        if (w * h != inv.getSizeInventory()) return Optional.empty();
        var container = new TransientCraftingContainer(DUMMY_MENU, w, h);
        for (int i = 0; i < inv.getSizeInventory(); i++) container.setItem(i, Stacks1122.toModern(inv.getStackInSlot(i)));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, level).map(r -> new Match(r, container));
    }

    /** The result of the grid by the modern recipes, or empty. */
    public static ItemStack modernResult(InventoryCrafting inv, World world) {
        try {
            var level = Inventories1122.level(world);
            return find(inv, world).map(m -> Stacks1122.fromModern(m.recipe().assemble(m.container(), level.registryAccess())))
                    .orElse(ItemStack.EMPTY);
        } catch (RuntimeException | LinkageError e) {
            return ItemStack.EMPTY;
        }
    }

    /**
     * Vanilla's log to planks recipe for grids read while mods load (a sawmill, a chipper, a wood-processing machine builds its table
     * from the crafting result of every log): the modern recipe manager does not exist then, and vanilla's recipes are not in the
     * legacy registry. Only meaningful when {@link #modernResult} found nothing; empty when the grid is not one log.
     */
    public static ItemStack earlyResult(InventoryCrafting inv) {
        try {
            ItemStack only = ItemStack.EMPTY;
            for (int i = 0; i < inv.getSizeInventory(); i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (s.isEmpty()) continue;
                if (!only.isEmpty()) return ItemStack.EMPTY;
                only = s;
            }
            if (only.isEmpty()) return ItemStack.EMPTY;
            int meta = only.getMetadata() & 3;
            Object planks = legacyconnector.v1_12_2.net.minecraft.init.Blocks.PLANKS;
            if (only.getItem() == legacyconnector.v1_12_2.net.minecraft.item.Item.getItemFromBlock(legacyconnector.v1_12_2.net.minecraft.init.Blocks.LOG)) {
                return new ItemStack((legacyconnector.v1_12_2.net.minecraft.block.Block) planks, 4, meta);
            }
            if (only.getItem() == legacyconnector.v1_12_2.net.minecraft.item.Item.getItemFromBlock(legacyconnector.v1_12_2.net.minecraft.init.Blocks.LOG2)) {
                return new ItemStack((legacyconnector.v1_12_2.net.minecraft.block.Block) planks, 4, 4 + (meta & 1));
            }
        } catch (RuntimeException | LinkageError e) {
            // not resolvable yet: no result
        }
        return ItemStack.EMPTY;
    }

    /** What the modern recipe leaves in the grid (buckets, ...), laid out over the whole legacy grid; null when no modern recipe matches. */
    public static NonNullList<ItemStack> modernRemaining(InventoryCrafting inv, World world) {
        try {
            var match = find(inv, world);
            if (match.isEmpty()) return null;
            var m = match.get();
            var rest = m.recipe().getRemainingItems(m.container());
            NonNullList<ItemStack> out = NonNullList.withSize(inv.getSizeInventory(), ItemStack.EMPTY);
            for (int k = 0; k < rest.size() && k < out.size(); k++) {
                out.set(k, Stacks1122.fromModern(rest.get(k)));
            }
            return out;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Forge's ItemCraftedEvent for a legacy result slot, through the modern event (legacy handlers hear it from the event bridge). */
    public static void firePlayerCrafted(EntityPlayer player, ItemStack stack, InventoryCrafting matrix) {
        var p = Inventories1122.player(player);
        if (p == null) return;
        var grid = new net.minecraft.world.SimpleContainer(matrix.getSizeInventory());
        for (int i = 0; i < matrix.getSizeInventory(); i++) grid.setItem(i, Stacks1122.toModern(matrix.getStackInSlot(i)));
        net.minecraftforge.event.ForgeEventFactory.firePlayerCraftingEvent(p, Stacks1122.toModern(stack), grid);
    }
}

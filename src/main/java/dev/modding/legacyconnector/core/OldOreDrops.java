package dev.modding.legacyconnector.core;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Iron and gold ore dropped themselves until 1.17 made them drop raw metal. A legacy mod that looks through a block's drops (a pickaxe that turns some
 * of them into clusters, #721) compares them with the ore block, so it is shown that; a drop it leaves alone stays the raw metal in the world.
 */
public final class OldOreDrops {
    private OldOreDrops() {}

    /** The drop of {@code broken} as versions before 1.17 had it, or null when that is no different. */
    public static ItemStack asBefore(BlockState broken, ItemStack drop) {
        Item old = null;
        if (drop.is(Items.RAW_IRON) && (broken.is(Blocks.IRON_ORE) || broken.is(Blocks.DEEPSLATE_IRON_ORE))) old = Items.IRON_ORE;
        else if (drop.is(Items.RAW_GOLD) && (broken.is(Blocks.GOLD_ORE) || broken.is(Blocks.DEEPSLATE_GOLD_ORE))) old = Items.GOLD_ORE;
        return old == null ? null : new ItemStack(old, drop.getCount());
    }

    /** What goes into the world for a stack {@link #asBefore} made: the raw metal while it still is that ore, else the stack as the mod left it. */
    public static ItemStack asNow(ItemStack shown) {
        if (shown.is(Items.IRON_ORE)) return new ItemStack(Items.RAW_IRON, shown.getCount());
        if (shown.is(Items.GOLD_ORE)) return new ItemStack(Items.RAW_GOLD, shown.getCount());
        return shown;
    }

}

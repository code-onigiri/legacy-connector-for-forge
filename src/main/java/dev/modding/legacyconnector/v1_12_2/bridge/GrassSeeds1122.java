package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.level.BlockEvent;

/**
 * Forge 1.12's grass seed list ({@code MinecraftForge.addGrassSeed}): broken tall grass dropped, one time in eight, a seed picked by
 * weight from the list, which starts with wheat seeds of weight 10. The modern short grass and fern keep their own wheat seed loot;
 * the mods' seeds are rolled alongside with their share of the list's weight, through the block drops event.
 */
public final class GrassSeeds1122 {
    private static final int WHEAT_WEIGHT = 10;

    private record Seed(ItemStack stack, int weight) {}

    private static final List<Seed> SEEDS = new ArrayList<>();
    private static boolean listening;

    private GrassSeeds1122() {}

    public static synchronized void add(ItemStack seed, int weight) {
        if (seed == null || seed.isEmpty() || weight <= 0) return;
        SEEDS.add(new Seed(seed.copy(), weight));
        if (!listening) {
            listening = true;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(GrassSeeds1122::onBreak);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) return;
        if (event.getPlayer() != null && event.getPlayer().isCreative()) return;
        var state = event.getState();
        if (!state.is(Blocks.GRASS) && !state.is(Blocks.FERN)) return;
        var tool = event.getPlayer() == null ? net.minecraft.world.item.ItemStack.EMPTY : event.getPlayer().getMainHandItem();
        if (tool.canPerformAction(net.minecraftforge.common.ToolActions.SHEARS_DIG)) return; // shears take the grass itself
        var random = ThreadLocalRandom.current();
        if (random.nextInt(8) != 0) return;
        ItemStack picked = null;
        synchronized (GrassSeeds1122.class) {
            int total = WHEAT_WEIGHT;
            for (Seed s : SEEDS) total += s.weight();
            int roll = random.nextInt(total) - WHEAT_WEIGHT;
            if (roll < 0) return; // wheat seeds: the modern loot table's own roll
            for (Seed s : SEEDS) {
                roll -= s.weight();
                if (roll < 0) {
                    picked = s.stack().copy();
                    break;
                }
            }
        }
        if (picked == null) return;
        var modern = Stacks1122.toModern(picked);
        if (modern.isEmpty()) return;
        Block.popResource(level, event.getPos(), modern);
    }
}

package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.level.BlockEvent;

/**
 * Forge 1.7.10's grass seed list ({@code MinecraftForge.addGrassSeed}).
 */
public final class GrassSeeds1710 {
    private static final int WHEAT_WEIGHT = 10;

    private record Seed(ItemStack stack, int weight) {}

    private static final List<Seed> SEEDS = new ArrayList<>();
    private static boolean listening;

    private GrassSeeds1710() {}

    public static synchronized void add(ItemStack seed, int weight) {
        if (seed == null || seed.getItem() == null || weight <= 0) return;
        SEEDS.add(new Seed(seed.copy(), weight));
        if (!listening) {
            listening = true;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(GrassSeeds1710::onBreak);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        var player = event.getPlayer();
        if (player != null && player.isCreative()) return;
        var state = event.getState();
        if (!state.is(Blocks.GRASS) && !state.is(Blocks.FERN)) return;
        if (player != null && player.getMainHandItem().canPerformAction(net.minecraftforge.common.ToolActions.SHEARS_DIG)) return;
        var random = ThreadLocalRandom.current();
        if (random.nextInt(8) != 0) return;
        ItemStack picked = null;
        synchronized (GrassSeeds1710.class) {
            int total = WHEAT_WEIGHT;
            for (Seed s : SEEDS) total += s.weight();
            int roll = random.nextInt(total) - WHEAT_WEIGHT;
            if (roll < 0) return;
            for (Seed s : SEEDS) {
                roll -= s.weight();
                if (roll < 0) {
                    picked = s.stack().copy();
                    break;
                }
            }
        }
        if (picked == null) return;
        var modern = ItemBridge.toModern(picked.getItem(), Math.max(1, ItemStack.mcc$get$stackSize(picked)), picked.getItemDamage());
        if (modern.isEmpty()) return;
        var pos = event.getPos();
        level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, modern));
    }
}

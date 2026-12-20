package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Map;
import java.util.PriorityQueue;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.12's {@code Block.randomTick} called {@code updateTick}: a vanilla crop, sapling, stem or vine grew in updateTick, and a scheduled update
 * ({@code World.scheduleUpdate}, as growth accelerators use) ran exactly that. 1.21 moved the work into {@code randomTick} and left the scheduled
 * tick of those blocks empty, so a legacy scheduled update of a modern block that ticks randomly but has no scheduled tick of its own runs its
 * random tick when it is due. Blocks with a scheduled tick of their own (legacy blocks' hosts, fire, liquids, redstone) are scheduled as before.
 */
public final class ScheduledTicks1122 {
    private ScheduledTicks1122() {}

    /** Whether the block's class (below BlockBehaviour) declares the scheduled {@code tick}. */
    private static final ClassValue<Boolean> OWN_TICK = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Block.class && c != BlockBehaviour.class && c != Object.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("tick", BlockState.class, ServerLevel.class, BlockPos.class, RandomSource.class);
                    return true;
                } catch (NoSuchMethodException | LinkageError e) {
                    // look at the superclass
                }
            }
            return false;
        }
    };

    /** Whether 1.12's scheduled update of this block is the modern block's random tick. */
    public static boolean runsAsRandomTick(BlockState state) {
        return state != null && !(state.getBlock() instanceof dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block)
                && state.isRandomlyTicking() && !OWN_TICK.get(state.getBlock().getClass());
    }

    private record Due(BlockPos pos, Block block, long time, long order) {}

    private record Key(BlockPos pos, Block block) {}

    /** One level's waiting updates, by due time, and their keys (1.12 kept one pending update per position and block). */
    private static final class Queue {
        final PriorityQueue<Due> due = new PriorityQueue<>((a, b) -> a.time != b.time ? Long.compare(a.time, b.time) : Long.compare(a.order, b.order));
        final java.util.Set<Key> keys = new java.util.HashSet<>();
    }

    private static final Map<ServerLevel, Queue> QUEUES = new WeakHashMap<>();
    private static long order;
    private static boolean listening;

    /**
     * Schedules a legacy update of the block at {@code pos} that 1.21 runs as a random tick; false when the block keeps its own scheduled tick
     * (or is not there), so the caller schedules the modern tick as before.
     */
    public static boolean schedule(ServerLevel level, BlockPos pos, Block block, int delay) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(block) || !runsAsRandomTick(state)) return false;
        synchronized (QUEUES) {
            if (!listening) {
                listening = true;
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                        (net.minecraftforge.event.TickEvent.LevelTickEvent e) -> {
                            if (e.level instanceof ServerLevel sl) run(sl);
                        });
            }
            var queue = QUEUES.computeIfAbsent(level, l -> new Queue());
            BlockPos at = pos.immutable();
            if (queue.keys.add(new Key(at, block))) queue.due.add(new Due(at, block, level.getGameTime() + Math.max(0, delay), order++));
        }
        return true;
    }

    /** Whether such an update is waiting at {@code pos} (1.12's isUpdateScheduled). */
    public static boolean pending(ServerLevel level, BlockPos pos, Block block) {
        synchronized (QUEUES) {
            var queue = QUEUES.get(level);
            return queue != null && queue.keys.contains(new Key(pos.immutable(), block));
        }
    }

    private static void run(ServerLevel level) {
        java.util.List<Due> due = null;
        synchronized (QUEUES) {
            var queue = QUEUES.get(level);
            if (queue == null || queue.due.isEmpty()) return;
            long now = level.getGameTime();
            while (!queue.due.isEmpty() && queue.due.peek().time <= now) {
                if (due == null) due = new java.util.ArrayList<>();
                Due d = queue.due.poll();
                queue.keys.remove(new Key(d.pos, d.block));
                due.add(d);
            }
        }
        if (due == null) return;
        for (Due d : due) {
            if (!level.isLoaded(d.pos)) continue;
            BlockState state = level.getBlockState(d.pos);
            if (!state.is(d.block)) continue;
            try {
                state.randomTick(level, d.pos, level.getRandom());
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Ticks").debug("Scheduled update of {} at {} failed", d.block, d.pos, e);
            }
        }
    }
}

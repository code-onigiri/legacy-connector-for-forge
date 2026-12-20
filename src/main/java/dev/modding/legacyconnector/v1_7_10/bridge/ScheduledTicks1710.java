package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;
import java.util.function.LongPredicate;
import legacyconnector.v1_7_10.net.minecraft.world.NextTickListEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.TickPriority;

/**
 * 1.7.10's scheduled-tick queues ({@code WorldServer.pendingTickListEntriesTreeSet}, {@code ...HashSet}, {@code ...ThisTick}) as live views
 * of the modern level's block ticks: reads list what the level has scheduled now, {@code add} schedules the tick (delay from the entry's due
 * time, its priority), {@code remove} takes the ticks of that block at that position off the schedule. Off the server thread, or without a
 * level, the views are empty and writes are ignored.
 */
public final class ScheduledTicks1710 {
    private ScheduledTicks1710() {}

    /** The level's scheduled block ticks whose due time passes the filter, as 1.7.10 entries. */
    public static List<NextTickListEntry> snapshot(ServerLevel level, LongPredicate due) {
        List<NextTickListEntry> out = new ArrayList<>();
        if (level == null || !level.getServer().isSameThread()) return out;
        for (var holder : level.getChunkSource().chunkMap.getChunks()) {
            var chunk = holder.getTickingChunk();
            if (chunk == null || !(chunk.getBlockTicks() instanceof LevelChunkTicks<Block> ticks)) continue;
            ticks.getAll().forEach(t -> {
                if (!due.test(t.triggerTick())) return;
                BlockPos p = t.pos();
                var entry = new NextTickListEntry(p.getX(), p.getY(), p.getZ(), BlockBridge.legacyBlock(t.type().defaultBlockState()));
                entry.setScheduledTime(t.triggerTick());
                entry.setPriority(t.priority().getValue());
                out.add(entry);
            });
        }
        return out;
    }

    /** How many block ticks the level has scheduled (cheap: no entries are built). */
    public static int count(ServerLevel level) {
        if (level == null || !level.getServer().isSameThread()) return 0;
        return level.getBlockTicks().count();
    }

    /** Schedules the entry's tick on the level: due at its scheduled time (at least next tick), with its priority. */
    public static boolean schedule(ServerLevel level, NextTickListEntry e) {
        if (level == null || e == null || !level.getServer().isSameThread()) return false;
        Block block = BlockBridge.modernBlock(e.func_151351_a());
        if (block == null) return false;
        int delay = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, e.scheduledTime - level.getGameTime()));
        BlockPos pos = new BlockPos(e.xCoord, e.yCoord, e.zCoord);
        level.scheduleTick(pos, block, delay, TickPriority.byValue(Math.max(-3, Math.min(3, e.priority))));
        return true;
    }

    /** Takes the scheduled ticks at the entry's position off the schedule. */
    public static boolean unschedule(ServerLevel level, Object o) {
        if (level == null || !(o instanceof NextTickListEntry e) || !level.getServer().isSameThread()) return false;
        BlockPos pos = new BlockPos(e.xCoord, e.yCoord, e.zCoord);
        Block block = BlockBridge.modernBlock(e.func_151351_a());
        boolean had = block != null && level.getBlockTicks().hasScheduledTick(pos, block);
        if (had) level.getBlockTicks().clearArea(new net.minecraft.world.level.levelgen.structure.BoundingBox(pos));
        return had;
    }

    /** The TreeSet / HashSet queues: every scheduled tick, ordered as 1.7.10 ordered them (due time, priority, insertion). */
    public static final class LiveSet extends TreeSet<NextTickListEntry> {
        private final java.util.function.Supplier<ServerLevel> level;

        public LiveSet(java.util.function.Supplier<ServerLevel> level) {
            this.level = level;
        }

        private TreeSet<NextTickListEntry> view() {
            return new TreeSet<>(snapshot(level.get(), t -> true));
        }

        @Override public int size() { return count(level.get()); }
        @Override public boolean isEmpty() { return size() == 0; }
        @Override public boolean contains(Object o) { return view().contains(o); }
        @Override public Iterator<NextTickListEntry> iterator() {
            Iterator<NextTickListEntry> it = view().iterator();
            return new Iterator<>() {
                NextTickListEntry last;
                @Override public boolean hasNext() { return it.hasNext(); }
                @Override public NextTickListEntry next() { return last = it.next(); }
                @Override public void remove() { unschedule(level.get(), last); }
            };
        }
        @Override public Iterator<NextTickListEntry> descendingIterator() { return view().descendingIterator(); }
        @Override public Object[] toArray() { return view().toArray(); }
        @Override public <T> T[] toArray(T[] a) { return view().toArray(a); }
        @Override public boolean add(NextTickListEntry e) { return schedule(level.get(), e); }
        @Override public boolean remove(Object o) { return unschedule(level.get(), o); }
        @Override public boolean addAll(Collection<? extends NextTickListEntry> c) {
            boolean any = false;
            for (NextTickListEntry e : c) any |= add(e);
            return any;
        }
        @Override public boolean removeAll(Collection<?> c) {
            boolean any = false;
            for (Object o : c) any |= remove(o);
            return any;
        }
        @Override public void clear() { for (NextTickListEntry e : view()) unschedule(level.get(), e); }
        @Override public NextTickListEntry first() { return view().first(); }
        @Override public NextTickListEntry last() { return view().last(); }
        @Override public NextTickListEntry pollFirst() {
            TreeSet<NextTickListEntry> v = view();
            NextTickListEntry e = v.pollFirst();
            if (e != null) unschedule(level.get(), e);
            return e;
        }
        @Override public NextTickListEntry pollLast() {
            TreeSet<NextTickListEntry> v = view();
            NextTickListEntry e = v.pollLast();
            if (e != null) unschedule(level.get(), e);
            return e;
        }
        @Override public NextTickListEntry lower(NextTickListEntry e) { return view().lower(e); }
        @Override public NextTickListEntry floor(NextTickListEntry e) { return view().floor(e); }
        @Override public NextTickListEntry ceiling(NextTickListEntry e) { return view().ceiling(e); }
        @Override public NextTickListEntry higher(NextTickListEntry e) { return view().higher(e); }
        @Override public java.util.NavigableSet<NextTickListEntry> descendingSet() { return view().descendingSet(); }
        @Override public java.util.NavigableSet<NextTickListEntry> headSet(NextTickListEntry to, boolean incl) { return view().headSet(to, incl); }
        @Override public java.util.NavigableSet<NextTickListEntry> tailSet(NextTickListEntry from, boolean incl) { return view().tailSet(from, incl); }
        @Override public java.util.NavigableSet<NextTickListEntry> subSet(NextTickListEntry a, boolean ai, NextTickListEntry b, boolean bi) {
            return view().subSet(a, ai, b, bi);
        }
        @Override public java.util.SortedSet<NextTickListEntry> headSet(NextTickListEntry to) { return view().headSet(to); }
        @Override public java.util.SortedSet<NextTickListEntry> tailSet(NextTickListEntry from) { return view().tailSet(from); }
        @Override public java.util.SortedSet<NextTickListEntry> subSet(NextTickListEntry a, NextTickListEntry b) { return view().subSet(a, b); }
    }

    /** The this-tick list: the ticks due now; adding one schedules it for the next tick, removing one unschedules it. */
    public static final class DueList extends java.util.AbstractList<NextTickListEntry> {
        private final java.util.function.Supplier<ServerLevel> level;

        public DueList(java.util.function.Supplier<ServerLevel> level) {
            this.level = level;
        }

        private List<NextTickListEntry> view() {
            ServerLevel l = level.get();
            if (l == null) return List.of();
            long now = l.getGameTime();
            return snapshot(l, t -> t <= now);
        }

        @Override public NextTickListEntry get(int index) { return view().get(index); }
        @Override public int size() { return view().size(); }
        @Override public Iterator<NextTickListEntry> iterator() { return List.copyOf(view()).iterator(); }
        @Override public void add(int index, NextTickListEntry e) {
            ServerLevel l = level.get();
            if (l != null && e != null) {
                e.setScheduledTime(l.getGameTime());
                schedule(l, e);
            }
        }
        @Override public NextTickListEntry remove(int index) {
            NextTickListEntry e = view().get(index);
            unschedule(level.get(), e);
            return e;
        }
        @Override public boolean remove(Object o) { return unschedule(level.get(), o); }
        @Override public void clear() { for (NextTickListEntry e : view()) unschedule(level.get(), e); }
    }
}

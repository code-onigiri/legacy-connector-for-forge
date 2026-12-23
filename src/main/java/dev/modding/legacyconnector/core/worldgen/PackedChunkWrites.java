package dev.modding.legacyconnector.core.worldgen;

import java.util.Arrays;

/**
 * The block writes waiting for one chunk, one long each: the position in the chunk (4 + 4 + 12 bits), a source number (12 bits) and a value (32 bits,
 * a block state id or whatever the owner encodes). A position is held once: a later write replaces the earlier one, so filler a generator puts down
 * and builds over costs nothing. Order is kept as the last write of each position ({@link #put} with {@code inPlace} keeps the first write's turn).
 * Not thread safe: the owner guards it.
 */
public final class PackedChunkWrites {
    /** The answer for a position without a write; not a legal value. */
    public static final int NONE = Integer.MIN_VALUE;
    public static final int MAX_SOURCE = 0xFFF;
    private static final int MIN_Y = -2048;
    /** Object headers and fields of this object and its two arrays. */
    private static final int OVERHEAD = 80;

    private long[] entries = new long[8];
    /** {@code taken}: table slots in use, those of removed writes included. */
    private int used, live, taken;
    /** Open addressing by position: index into {@link #entries} plus one, 0 = free. Slots are never freed, only pointed at a newer entry. */
    private int[] table = new int[16];

    @FunctionalInterface
    public interface Visitor {
        void write(int x, int y, int z, int value, int source);
    }

    private static int position(int x, int y, int z) {
        int dy = y - MIN_Y;
        if (dy < 0 || dy > 0xFFF) throw new IllegalArgumentException("y " + y);
        return dy << 8 | (z & 15) << 4 | x & 15;
    }

    private static long pack(int position, int value, int source) {
        return (long) position << 44 | (long) (source & MAX_SOURCE) << 32 | value & 0xFFFFFFFFL;
    }

    private static int position(long entry) {
        return (int) (entry >>> 44);
    }

    private static int source(long entry) {
        return (int) (entry >>> 32) & MAX_SOURCE;
    }

    /** The table slot of a position: the one that holds it, or the free one it would take. */
    private int slot(int position) {
        int mask = table.length - 1;
        int i = (position * 0x9E3779B9) >>> 12 & mask;
        while (table[i] != 0 && position(entries[table[i] - 1]) != position) i = i + 1 & mask;
        return i;
    }

    public int get(int x, int y, int z) {
        int at = table[slot(position(x, y, z))];
        return at == 0 ? NONE : (int) entries[at - 1];
    }

    /** The source of the write waiting at the position, or -1. */
    public int sourceOf(int x, int y, int z) {
        int at = table[slot(position(x, y, z))];
        return at == 0 || (int) entries[at - 1] == NONE ? -1 : source(entries[at - 1]);
    }

    /** Records a write; true when the position had none before. {@code inPlace}: a replaced write keeps its turn, else it goes to the end. */
    public boolean put(int x, int y, int z, int value, int source, boolean inPlace) {
        if (value == NONE) throw new IllegalArgumentException("reserved value");
        int position = position(x, y, z);
        int slot = slot(position);
        int at = table[slot];
        boolean had = at != 0 && (int) entries[at - 1] != NONE;
        if (had && (inPlace || at == used)) {
            entries[at - 1] = pack(position, value, source);
            return false;
        }
        if (had) entries[at - 1] = pack(position, NONE, 0);
        if (used == entries.length) {
            makeRoom();
            slot = slot(position);
        }
        entries[used++] = pack(position, value, source);
        if (table[slot] == 0) taken++;
        table[slot] = used;
        if (!had) live++;
        if (taken * 4 > table.length * 3) reindex(live * 2 > table.length ? table.length * 2 : table.length);
        return !had;
    }

    /** Forgets the write waiting at the position; false when there is none. */
    public boolean remove(int x, int y, int z) {
        int position = position(x, y, z);
        int at = table[slot(position)];
        if (at == 0 || (int) entries[at - 1] == NONE) return false;
        entries[at - 1] = pack(position, NONE, 0);
        live--;
        return true;
    }

    /** Drops replaced entries when they are an eighth of the array or more, else grows it by a half. */
    private void makeRoom() {
        // the entry being replaced right now is already marked but still indexed: it is dropped here and indexed again by put
        int dead = 0;
        for (int i = 0; i < used; i++) if ((int) entries[i] == NONE) dead++;
        if (dead * 8 < used) {
            entries = Arrays.copyOf(entries, used + (used >> 1));
            return;
        }
        int n = 0;
        for (int i = 0; i < used; i++) if ((int) entries[i] != NONE) entries[n++] = entries[i];
        used = n;
        reindex(table.length);
    }

    private void reindex(int size) {
        table = new int[size];
        taken = 0;
        for (int i = 0; i < used; i++) {
            if ((int) entries[i] == NONE) continue;
            table[slot(position(entries[i]))] = i + 1;
            taken++;
        }
    }

    /** The waiting writes in order; {@code x} and {@code z} are 0-15. */
    public void forEach(Visitor visitor) {
        for (int i = 0; i < used; i++) {
            long e = entries[i];
            if ((int) e == NONE) continue;
            int p = position(e);
            visitor.write(p & 15, (p >> 8) + MIN_Y, p >> 4 & 15, (int) e, source(e));
        }
    }

    public int size() {
        return live;
    }

    /** Heap this object takes. */
    public int bytes() {
        return OVERHEAD + entries.length * 8 + table.length * 4;
    }
}

package dev.modding.legacyconnector.core.client;

/**
 * Smooth lighting blends a face's light from the four corners of its cell, by how far the face reaches into it. A model taller or wider than its
 * block (a two block high machine) reaches past the cell: the weights became 2 and -1, the brightness went over 1 and overflowed its colour byte,
 * and the top was black. Forge's own block light pipeline, on by default in 1.12.2, kept both within their range.
 */
public final class CellLight {
    private CellLight() {}

    /** Keeps a face's extents (and their complements) within the cell: what lies outside takes the light of the nearest corner. */
    public static void clampToCell(float[] extents) {
        for (int i = 0; i < extents.length; i++) extents[i] = Math.max(0.0F, Math.min(1.0F, extents[i]));
    }
}

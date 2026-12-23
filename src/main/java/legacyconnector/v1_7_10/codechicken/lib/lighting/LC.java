package legacyconnector.v1_7_10.codechicken.lib.lighting;

import legacyconnector.v1_7_10.codechicken.lib.vec.Rotation;
import legacyconnector.v1_7_10.codechicken.lib.vec.Vector3;

/**
 * A light coordinate: the side of a block a vertex lies on and the four weights (fa to fd) of the neighbouring light samples
 * its brightness is interpolated from. Computed here from the vertex position within the face (the original's formulas).
 */
public class LC implements Cloneable {
    public int side;
    public float fa;
    public float fb;
    public float fc;
    public float fd;

    public LC() {
    }

    public LC(int side, float fa, float fb, float fc, float fd) {
        set(side, fa, fb, fc, fd);
    }

    public LC(LC lc) {
        set(lc);
    }

    public LC set(int side, float fa, float fb, float fc, float fd) {
        this.side = side;
        this.fa = fa;
        this.fb = fb;
        this.fc = fc;
        this.fd = fd;
        return this;
    }

    public LC set(LC lc) {
        return set(lc.side, lc.fa, lc.fb, lc.fc, lc.fd);
    }

    public LC copy() {
        return new LC(this);
    }

    /** The coordinate of a vertex on the face with this normal; a normal along no axis has no face (side 12, the first weight only). */
    public LC compute(Vector3 vec, Vector3 normal) {
        int side = sideOf(normal);
        return side < 0 ? set(12, 1, 0, 0, 0) : compute(vec, side);
    }

    /** The coordinate of a vertex (block-relative position) of a face on the side; a face inside the block, not on its surface, counts as side + 6. */
    public LC compute(Vector3 vec, int side) {
        boolean onSurface = switch (side) {
            case 0 -> vec.y <= 0;
            case 1 -> vec.y >= 1;
            case 2 -> vec.z <= 0;
            case 3 -> vec.z >= 1;
            case 4 -> vec.x <= 0;
            case 5 -> vec.x >= 1;
            default -> false;
        };
        return computeO(vec, onSurface ? side : side + 6);
    }

    /** The coordinate for exactly this side value: the four weights are the vertex's position between the two axes across the side. */
    public LC computeO(Vector3 vec, int side) {
        float u = (float) vec.scalarProject(Rotation.axes[((side & 0xE) + 3) % 6]);
        float v = (float) vec.scalarProject(Rotation.axes[((side & 0xE) + 5) % 6]);
        return set(side, (1 - u) * (1 - v), (1 - u) * v, u * (1 - v), u * v);
    }

    private static int sideOf(Vector3 n) {
        if (n.y <= -0.99) return 0;
        if (n.y >= 0.99) return 1;
        if (n.z <= -0.99) return 2;
        if (n.z >= 0.99) return 3;
        if (n.x <= -0.99) return 4;
        if (n.x >= 0.99) return 5;
        return -1;
    }

    public LC clone() {
        return copy();
    }

    public String toString() {
        return "LC(" + side + ": " + fa + ", " + fb + ", " + fc + ", " + fd + ")";
    }
}

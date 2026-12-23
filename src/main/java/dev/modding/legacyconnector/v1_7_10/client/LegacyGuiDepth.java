package dev.modding.legacyconnector.v1_7_10.client;

import org.joml.Matrix4f;

/**
 * The depth the HUD and the screens sit at. Up to 1.12.2 their model-view was moved to z -2000 under an orthographic projection from 1000 to 3000;
 * now it is about -11000 under one that reaches further. Legacy code that replaces the projection in there (a minimap drawing its map into a
 * framebuffer) sets the old range again for the rest of its drawing, which clips everything at the modern depth.
 */
final class LegacyGuiDepth {
    static final float OLD_DEPTH = -2000.0F;

    private LegacyGuiDepth() {}

    /** The move along z that brings the origin of {@code modelView} (the modern base with the pose on it) to the old depth. */
    static float shift(Matrix4f modelView) {
        return OLD_DEPTH - modelView.m32();
    }

    /**
     * Whether the pose the base was folded into still lies at the depth it had then ({@code begun}, NaN: the code had loaded the identity before): only
     * then does its depth stand for the old -2000. Code that loads a model-view of its own places its drawing itself.
     */
    static boolean untouched(Matrix4f pose, float begun) {
        return Math.abs(pose.m32() - begun) < 0.01F;
    }

    /** Takes the modern base model-view and the move to the old depth out of {@code pose} again. */
    static Matrix4f unfold(Matrix4f pose, Matrix4f base, float shift) {
        return pose.translateLocal(0, 0, -shift).mulLocal(new Matrix4f(base).invert());
    }
}

package dev.modding.legacyconnector.v1_7_10.client;

import org.joml.Matrix3d;

/**
 * A 1.7.10 camera hook ({@code EntityRenderer.setupCameraTransform}, after the roll and before {@code orientCamera} turned the view by pitch and
 * yaw) multiplied an arbitrary rotation M into the view in front of the pitch and the yaw: {@code view = Rz(roll) * M * Rx(pitch) * Ry(yaw + 180)}.
 * Modern code only exposes roll, pitch and yaw ({@code view = Rz(roll) * Rx(pitch) * Ry(yaw + 180)}), so M is folded into those three angles
 * by composing the whole matrix and reading the angles back. Adding M's own Euler angles to them (what this replaced) is right only while M is
 * a pure roll, or pitch is zero: a flight turn (a yaw in M) seen at any other pitch turned the view about the wrong axis, to the other side of where
 * the player flew.
 */
public final class LegacyCameraAngles {
    private LegacyCameraAngles() {}

    /** Roll, pitch and yaw in degrees (modern convention) that give the same view as {@code Rz(roll) * m * Rx(pitch) * Ry(yaw + 180)}. */
    public static float[] fold(Matrix3d m, float roll, float pitch, float yaw) {
        Matrix3d view = new Matrix3d().rotateZ(Math.toRadians(roll)).mul(m).rotateX(Math.toRadians(pitch)).rotateY(Math.toRadians(yaw + 180.0F));
        // view = Rz(r) * Rx(p) * Ry(q): row 2 is (-cos p sin q, sin p, cos p cos q), row 0 and 1 give r
        double sinP = Math.max(-1.0, Math.min(1.0, view.m12()));
        double p = Math.asin(sinP);
        double q = Math.atan2(-view.m02(), view.m22());
        double r = Math.atan2(-view.m10(), view.m11());
        if (Math.hypot(view.m02(), view.m22()) < 1.0e-5) {
            // straight up or down (where the mouse stops): roll and yaw turn about the same axis and both answers above are rounding noise.
            // The yaw stays the camera's own and the roll takes the rest: Rz(r) = view * (Rx(p) * Ry(q))^-1
            q = Math.toRadians(yaw + 180.0F);
            Matrix3d rest = view.mul(new Matrix3d().rotateX(p).rotateY(q).transpose(), new Matrix3d());
            r = Math.atan2(rest.m01(), rest.m00());
        }
        float newYaw = (float) Math.toDegrees(q) - 180.0F;
        newYaw = (float) (newYaw - Math.floor((newYaw + 180.0F) / 360.0F) * 360.0F);
        return new float[] {(float) Math.toDegrees(r), (float) Math.toDegrees(p), newYaw};
    }
}

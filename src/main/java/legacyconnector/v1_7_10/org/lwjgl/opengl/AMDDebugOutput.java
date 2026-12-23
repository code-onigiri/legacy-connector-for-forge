package legacyconnector.v1_7_10.org.lwjgl.opengl;

/** Legacy {@code org.lwjgl.opengl.AMDDebugOutput}: LWJGL 3's class plus LWJGL 2's {@link AMDDebugOutputCallback} overload. */
public class AMDDebugOutput extends org.lwjgl.opengl.AMDDebugOutput {
    protected AMDDebugOutput() {
    }

    public static void glDebugMessageCallbackAMD(AMDDebugOutputCallback callback) {
        AMDDebugOutputCallback.install(callback);
    }
}

package legacyconnector.v1_7_10.org.lwjgl.opengl;

/** Legacy {@code org.lwjgl.opengl.ARBDebugOutput}: LWJGL 3's class plus LWJGL 2's {@link ARBDebugOutputCallback} overload. */
public class ARBDebugOutput extends org.lwjgl.opengl.ARBDebugOutput {
    protected ARBDebugOutput() {
    }

    public static void glDebugMessageCallbackARB(ARBDebugOutputCallback callback) {
        ARBDebugOutputCallback.install(callback);
    }
}

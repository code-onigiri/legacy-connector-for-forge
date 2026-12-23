package legacyconnector.v1_12_2.org.lwjgl.opengl;

/** LWJGL 2's callback object for AMD_debug_output debug output; {@link AMDDebugOutput} hands it to LWJGL 3's native callback (as {@link KHRDebugCallback}). */
public final class AMDDebugOutputCallback {
    /** Receives the driver's debug messages. */
    public interface Handler {
        void handleMessage(int id, int category, int severity, String message);
    }

    private static Object KEEP;

    private final Handler handler;

    public AMDDebugOutputCallback() {
        this((id, category, severity, message) -> System.err.println("[AMD_debug_output] id=" + id + " severity=" + severity + ": " + message));
    }

    public AMDDebugOutputCallback(Handler handler) {
        this.handler = handler;
    }

    public Handler getHandler() {
        return handler;
    }

    /** Binds this callback to the current context's debug output (a no-op when the driver has no such extension). */
    static void install(AMDDebugOutputCallback callback) {
        try {
            if (callback == null) {
                org.lwjgl.opengl.AMDDebugOutput.glDebugMessageCallbackAMD(null, 0L);
                return;
            }
            Handler h = callback.handler;
            var lwjgl3 = org.lwjgl.opengl.GLDebugMessageAMDCallback.create((id, category, severity, length, message, userParam) ->
                    h.handleMessage(id, category, severity, org.lwjgl.opengl.GLDebugMessageAMDCallback.getMessage(length, message)));
            org.lwjgl.opengl.AMDDebugOutput.glDebugMessageCallbackAMD(lwjgl3, 0L);
            KEEP = lwjgl3; // the native callback must outlive this call
        } catch (Throwable t) {
            // no debug output on this context: the mod only wanted extra diagnostics
        }
    }
}

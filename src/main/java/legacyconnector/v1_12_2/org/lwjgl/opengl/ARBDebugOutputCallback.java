package legacyconnector.v1_12_2.org.lwjgl.opengl;

/** LWJGL 2's callback object for ARB_debug_output debug output; {@link ARBDebugOutput} hands it to LWJGL 3's native callback (as {@link KHRDebugCallback}). */
public final class ARBDebugOutputCallback {
    /** Receives the driver's debug messages. */
    public interface Handler {
        void handleMessage(int source, int type, int id, int severity, String message);
    }

    private static Object KEEP;

    private final Handler handler;

    public ARBDebugOutputCallback() {
        this((source, type, id, severity, message) -> System.err.println("[ARB_debug_output] id=" + id + " severity=" + severity + ": " + message));
    }

    public ARBDebugOutputCallback(Handler handler) {
        this.handler = handler;
    }

    public Handler getHandler() {
        return handler;
    }

    /** Binds this callback to the current context's debug output (a no-op when the driver has no such extension). */
    static void install(ARBDebugOutputCallback callback) {
        try {
            if (callback == null) {
                org.lwjgl.opengl.ARBDebugOutput.glDebugMessageCallbackARB(null, 0L);
                return;
            }
            Handler h = callback.handler;
            var lwjgl3 = org.lwjgl.opengl.GLDebugMessageARBCallback.create((source, type, id, severity, length, message, userParam) ->
                    h.handleMessage(source, type, id, severity, org.lwjgl.opengl.GLDebugMessageARBCallback.getMessage(length, message)));
            org.lwjgl.opengl.ARBDebugOutput.glDebugMessageCallbackARB(lwjgl3, 0L);
            KEEP = lwjgl3; // the native callback must outlive this call
        } catch (Throwable t) {
            // no debug output on this context: the mod only wanted extra diagnostics
        }
    }
}

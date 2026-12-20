package dev.modding.legacyconnector.client.renderoracle;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Records the legacy rendering calls of a render oracle scenario (see {@link RenderOracle}): the entry points of the GL emulation (the
 * shim's GL11 to GL30, 1.12's GlStateManager and OpenGlHelper, both Tessellators, the 1.12 vertex uploader, the texture managers' binds and the
 * framebuffers) start with a one-line hook {@code if (RenderTrace.on) RenderTrace.op("GL11.glEnable", cap);}. While no scenario records,
 * {@link #on} is false and a hook costs one static field read.
 *
 * <p>Only calls made from outside the emulation are kept: GlStateManager calling the shim's GL11, a Framebuffer calling OpenGlHelper or a
 * display list replaying its calls are the emulation's own business, and the reference interprets the outer call itself. That is what lets
 * the oracle see a call the emulation drops (a texture generation switch that never reached GL11 is still in the trace). The one exception is
 * the client-array emitter: a glDrawArrays is recorded as the glBegin/glVertex/glEnd calls it expands to.</p>
 *
 * <p>This class references no client or shim type, so a dedicated server that loads a hooked shim class never loads more than this.</p>
 */
public final class RenderTrace {
    /** Whether a scenario records now. Set and read on the render thread only. */
    public static boolean on;

    /** One legacy call: its name ({@code Owner.method}) and its arguments, buffers copied to arrays. */
    public record Op(String name, Object[] args, String note) {
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(name).append('(');
            for (int i = 0; i < args.length; i++) {
                if (i > 0) sb.append(", ");
                Object a = args[i];
                if (a instanceof float[] f) sb.append(java.util.Arrays.toString(f.length > 16 ? java.util.Arrays.copyOf(f, 16) : f));
                else if (a instanceof double[] d) sb.append(java.util.Arrays.toString(d.length > 16 ? java.util.Arrays.copyOf(d, 16) : d));
                else if (a instanceof int[] n) sb.append(java.util.Arrays.toString(n.length > 16 ? java.util.Arrays.copyOf(n, 16) : n));
                else if (a instanceof byte[] n) sb.append("byte[").append(n.length).append(']');
                else if (a != null && a.getClass().getName().startsWith("legacyconnector.")) sb.append(a.getClass().getSimpleName()).append('@').append(Integer.toHexString(System.identityHashCode(a)));
                else sb.append(a);
            }
            sb.append(')');
            return note == null ? sb.toString() : sb.append("   [").append(note).append(']').toString();
        }
    }

    private static List<Op> ops = new ArrayList<>();
    private static Thread thread;
    /** Converts version-specific arguments (a 1.12 BufferBuilder into its vertices) when they are recorded; set by the oracle. */
    static Function<Object, Object> converter = a -> a;
    /** In a live trace: describes the GL state at each recorded call (bound framebuffer, masks...); set by the oracle. */
    static java.util.function.Supplier<String> annotator;
    /** A live trace (a real frame, see RenderOracle.traceFrames) annotates every call; a scenario run does not. */
    static boolean live;

    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** Classes of the emulation itself: what they call is not a legacy call. */
    private static final String[] INSIDE = {
        "legacyconnector.v1_7_10.org.lwjgl.",
        "legacyconnector.v1_12_2.org.lwjgl.",
        "legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator",
        "legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper",
        "legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager",
        "legacyconnector.v1_7_10.net.minecraft.client.shader.Framebuffer",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.OpenGlHelper",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.Tessellator",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.WorldVertexBufferUploader",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.BufferBuilder",
        "legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureManager",
        "legacyconnector.v1_12_2.net.minecraft.client.shader.Framebuffer",
        "dev.modding.legacyconnector.",
        "com.mojang.",
        "net.minecraft.",
        "net.neoforged.",
    };
    private static final String OWN = RenderTrace.class.getPackageName() + ".";
    private static final String EMITTER = "dev.modding.legacyconnector.v1_7_10.client.ClientArrays$Emitter";

    private RenderTrace() {}

    /** Starts recording on this thread (the render thread). */
    static void start() {
        ops = new ArrayList<>();
        thread = Thread.currentThread();
        on = true;
    }

    /** Stops recording and returns what was recorded. */
    static List<Op> stop() {
        on = false;
        thread = null;
        List<Op> out = ops;
        ops = new ArrayList<>();
        return out;
    }

    /** A hooked legacy entry point was called. */
    public static void op(String name, Object... args) {
        if (!on || Thread.currentThread() != thread || !fromOutside()) return;
        Object[] copy = new Object[args.length];
        for (int i = 0; i < args.length; i++) copy[i] = copy(args[i]);
        ops.add(new Op(name, copy, live && annotator != null ? annotator.get() : null));
    }

    /** Something the emulation itself did (a batch flush): recorded whoever called it, ignored by the reference. */
    public static void event(String name, Object... args) {
        if (!on || Thread.currentThread() != thread) return;
        Object[] copy = new Object[args.length];
        for (int i = 0; i < args.length; i++) copy[i] = copy(args[i]);
        String caller = WALKER.walk(st -> st.filter(f -> f.getDeclaringClass() != RenderTrace.class).skip(1).limit(4)
                .map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName()).toList()).toString();
        String note = live && annotator != null ? annotator.get() + " from " + caller : "from " + caller;
        ops.add(new Op(name, copy, note));
    }

    /** Whether the hooked method's caller is legacy code (not the emulation calling itself). */
    private static boolean fromOutside() {
        Class<?> caller = WALKER.walk(s -> s.filter(f -> f.getDeclaringClass() != RenderTrace.class).skip(1).findFirst()
                .map(StackWalker.StackFrame::getDeclaringClass).orElse(null));
        if (caller == null) return true;
        String n = caller.getName();
        if (n.startsWith(OWN)) return true;
        for (Class<?> i : caller.getInterfaces()) if (i.getName().equals(EMITTER)) return true; // a client array expanded into immediate mode
        for (String p : INSIDE) if (n.startsWith(p)) return false;
        return true;
    }

    private static Object copy(Object a) {
        if (a == null) return null;
        if (a instanceof Buffer b) return copyBuffer(b);
        if (a instanceof float[] f) return f.clone();
        if (a instanceof double[] d) return d.clone();
        if (a instanceof int[] n) return n.clone();
        if (a instanceof byte[] n) return n.clone();
        if (a instanceof short[] n) return n.clone();
        if (a instanceof Number || a instanceof Boolean || a instanceof String || a instanceof Character || a instanceof Enum<?>) return a;
        return converter.apply(a);
    }

    /** The remaining content of a buffer (what the GL call would have read), as an array of its element type. */
    private static Object copyBuffer(Buffer b) {
        int p = b.position(), n = b.remaining();
        if (b instanceof FloatBuffer f) {
            float[] out = new float[n];
            for (int i = 0; i < n; i++) out[i] = f.get(p + i);
            return out;
        }
        if (b instanceof DoubleBuffer d) {
            double[] out = new double[n];
            for (int i = 0; i < n; i++) out[i] = d.get(p + i);
            return out;
        }
        if (b instanceof IntBuffer d) {
            int[] out = new int[n];
            for (int i = 0; i < n; i++) out[i] = d.get(p + i);
            return out;
        }
        if (b instanceof ShortBuffer d) {
            short[] out = new short[n];
            for (int i = 0; i < n; i++) out[i] = d.get(p + i);
            return out;
        }
        if (b instanceof ByteBuffer d) {
            byte[] out = new byte[n];
            for (int i = 0; i < n; i++) out[i] = d.get(p + i);
            return out;
        }
        return b.toString();
    }
}

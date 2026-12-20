package dev.modding.legacyconnector.core.glsl;

import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Consumer;

/**
 * A hook a legacy render state arms in its setup and disarms in its clear, run at the start of the buffer draw made between the two
 * ({@code BufferUploader.drawWithShader}, before the shader is read) with the draw's vertex format. Legacy GL state that a render type's own setup sets
 * after the state's shards ran (its texture coordinate generation and texture matrix, for one) reaches the draw this way, and a state no draw-mode
 * call had bound to a vertex format (a mod's own {@code RenderType} subclass) learns its format from the draw. Render thread only.
 */
public final class LegacyDrawHook {
    private LegacyDrawHook() {}

    private static Consumer<VertexFormat> armed;

    public static void arm(Consumer<VertexFormat> hook) {
        armed = hook;
    }

    /** Disarms {@code hook} if it is the armed one (a nested state's clear leaves another state's hook alone). */
    public static void disarm(Consumer<VertexFormat> hook) {
        if (armed == hook) armed = null;
    }

    /** The draw with vertex format {@code format} is about to read its shader; true when a legacy render state set it up. */
    public static boolean beforeDraw(VertexFormat format) {
        Consumer<VertexFormat> hook = armed;
        if (hook == null || format == null) return false;
        hook.accept(format);
        return true;
    }
}

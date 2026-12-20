package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.joml.Matrix4f;

/**
 * 1.7.10 drew the terrain as one display list per chunk section and pass ({@code RenderList.callLists} -> {@code glCallLists}); coremods replace that
 * call to bind a GLSL program around each list id. 1.21 draws each section from a vertex buffer instead. While a coremod hook stands in for the call,
 * every section draw gets a list id from this class for the duration of that draw: the hook's own {@code glCallList(id)} draws the section, with
 * the legacy program it bound (translated, in the block vertex layout) or the modern terrain shader when it bound none.
 *
 * <p>Vertices reach the program relative to the section's corner (as 1.7.10's lists held them, the section translation in the modelview matrix),
 * the block atlas on texture unit 0 and the lightmap on unit 1 (1.7.10's {@code OpenGlHelper.lightmapTexUnit}), lightmap coordinates in
 * {@code gl_MultiTexCoord1} on 1.7.10's 0..240 scale with its texture matrix.</p>
 */
public final class SectionLists {
    private SectionLists() {}

    /** Ids handed out for sections, far above the ids {@code glGenLists} gives (those count up from 1). */
    static final int BASE = 0x5EC00000;
    private static final int SPAN = 1 << 16;

    // render thread only: the section draw in progress
    private static int next;
    private static int currentId = -1;
    private static VertexBuffer buffer;
    private static Runnable original;
    private static final Matrix4f MODEL_VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static float alphaRef;

    /** The id of the section about to be drawn; {@link #end()} forgets it. */
    public static int begin(VertexBuffer sectionBuffer, Runnable draw, Matrix4f frustum, Matrix4f projection, float offsetX, float offsetY,
            float offsetZ, boolean translucent) {
        currentId = BASE + (next++ & (SPAN - 1));
        buffer = sectionBuffer;
        original = draw;
        MODEL_VIEW.set(frustum).translate(offsetX, offsetY, offsetZ);
        PROJECTION.set(projection);
        // 1.7.10 drew terrain with the alpha test on (GL_GREATER 0.1) except the translucent pass
        alphaRef = translucent ? -1.0F : 0.1F;
        return currentId;
    }

    public static void end() {
        currentId = -1;
        buffer = null;
        original = null;
    }

    /** True for an id of the section draw in progress (or of an earlier one, which draws nothing). */
    public static boolean owns(int list) {
        return list >= BASE && list < BASE + SPAN;
    }

    /** {@code glCallList} of a section id: draws the section. */
    public static void call(int list) {
        if (list != currentId || buffer == null || !RenderSystem.isOnRenderThread()) return;
        Runnable draw = original;
        original = null; // a list is drawn once per call, as glCallList would
        if (draw == null) return;
        if (!LegacyProgramDraw.section(buffer, MODEL_VIEW, PROJECTION, alphaRef)) draw.run();
    }
}

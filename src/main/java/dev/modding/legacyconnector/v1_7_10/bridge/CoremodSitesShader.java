package dev.modding.legacyconnector.v1_7_10.bridge;

import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.Site;

/**
 * Shader-pass places of 1.7.10's coremod sites (after {@link CoremodSitesClientGui}): the game's final draw of its framebuffer to the window, the
 * world draw of {@code EntityRenderer.updateCameraAndRender} and the terrain's display-list call. Coremods replace these calls to run full-screen post-processing passes over the
 * framebuffer (legacy GLSL programs drawn with {@code Framebuffer.framebufferRender}, which the layer translates and draws, see LegacyProgramDraw).
 * Client classes only; every place is keyed by the 1.7.10 method, no mod is known here.
 */
public final class CoremodSitesShader {
    private CoremodSitesShader() {}

    private static final Class<?> FRAMEBUFFER = legacyconnector.v1_7_10.net.minecraft.client.shader.Framebuffer.class;

    /**
     * Minecraft.runGameLoop: stands in for {@code framebufferMc.framebufferRender(displayWidth, displayHeight)}, the draw of the frame to the window
     * (after the GUI). Values: the main framebuffer, the window size. Modern place: the main target's {@code blitToScreen} at the end of the frame;
     * a hook that ran draws the frame itself (its own {@code framebufferRender} of the main framebuffer reaches the window).
     */
    public static final Site FRAME_TO_SCREEN = CoremodSites.site("frame drawn to the window", new Class<?>[] {FRAMEBUFFER, int.class, int.class},
            "net/minecraft/client/Minecraft.func_71411_J()V#replace:func_147615_c(II)V");

    /**
     * EntityRenderer.updateCameraAndRender: stands in for {@code renderWorld(partialTicks, finishTimeNano)} (the world, before the GUI). Values: the
     * entity renderer, the partial tick, the frame's end time. Modern place: right after the modern world draw; the legacy {@code renderWorld} the
     * hook calls has nothing left to do, what the hook adds (post-processing passes over the framebuffer) runs before the GUI as in 1.7.10.
     */
    public static final Site RENDER_WORLD = CoremodSites.site("world drawn", new Class<?>[] {
            legacyconnector.v1_7_10.net.minecraft.client.renderer.EntityRenderer.class, float.class, long.class},
            "net/minecraft/client/renderer/EntityRenderer.func_78480_b(F)V#replace:func_78471_a(FJ)V");

    /**
     * RenderList.callLists: stands in for {@code GL11.glCallLists(lists)}, the draw of the terrain's chunk display lists. Values: the list ids. Modern
     * place: each section's vertex buffer draw in {@code LevelRenderer.renderSectionLayer} (vanilla's terrain renderer), offered as one id of
     * {@link dev.modding.legacyconnector.v1_7_10.client.SectionLists}; the hook's {@code glCallList} of it draws the section, with the program the
     * hook bound around it. A renderer that replaces vanilla's terrain draw (Sodium) has no such call, so the hook does not run there.
     */
    public static final Site WORLD_LISTS = CoremodSites.site("terrain display lists drawn", new Class<?>[] {java.nio.IntBuffer.class},
            "net/minecraft/client/renderer/RenderList.func_78419_a()V#replace:glCallLists(Ljava/nio/IntBuffer;)V");

    private static final java.nio.IntBuffer ONE = java.nio.ByteBuffer.allocateDirect(4).order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();

    /**
     * {@link #WORLD_LISTS} for one section draw: the hooks get the section's list id; false when none ran (the caller draws). A hook that ran but drew
     * nothing leaves the section out, as its replaced {@code glCallLists} would have.
     */
    public static boolean sectionDrawn(int listId) {
        ONE.clear();
        ONE.put(0, listId);
        return WORLD_LISTS.stands(ONE);
    }

    /** Initialises the class (the start report counts these places). */
    public static void touch() {}

    /** {@link #FRAME_TO_SCREEN}: true when a hook drew the frame to the window, so the game's own draw is left out. */
    public static boolean frameToScreen(int width, int height) {
        if (!FRAME_TO_SCREEN.active()) return false;
        return FRAME_TO_SCREEN.stands(legacyconnector.v1_7_10.net.minecraft.client.shader.Framebuffer.mcc$main(), width, height);
    }

    /** {@link #RENDER_WORLD}, after the modern world draw. */
    public static void worldDrawn(float partialTicks) {
        if (!RENDER_WORLD.active()) return;
        var mc = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft();
        if (mc.entityRenderer == null) return;
        // a renderWorld the hooks call is the main view's, which is drawn already
        dev.modding.legacyconnector.v1_7_10.client.SecondView1710.inMainFrame(() -> RENDER_WORLD.stands(mc.entityRenderer, partialTicks, System.nanoTime()));
        // the passes leave the main target bound, as the GUI that follows expects; make sure of it
        net.minecraft.client.Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }
}

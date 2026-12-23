package dev.modding.legacyconnector.v1_7_10.client;

import dev.modding.legacyconnector.client.BoundGlTarget;
import dev.modding.legacyconnector.client.SecondWorldView;

/**
 * 1.7.10's {@code EntityRenderer.renderWorld} called by a mod for a view of its own (security cameras, portals, mirrors): the mod set
 * {@code Minecraft.renderViewEntity} to its camera, bound its framebuffer and set the viewport, and 1.7.10 drew the world from that entity into
 * it. Here the game draws that view with {@link SecondWorldView} into the framebuffer the mod has bound ({@link BoundGlTarget}), leaving the
 * main view as it was. The game draws its own view itself: with the main target bound, or from the main frame's world-drawn coremod place
 * ({@code CoremodSitesShader.RENDER_WORLD}), there is nothing to draw. 1.7.10's own chunk lists ({@code RenderGlobal.sortedWorldRenderers})
 * are not read: the view picks the game's sections in its frustum.
 */
public final class SecondView1710 {
    private static int mainFrameDepth;

    private SecondView1710() {}

    /** Runs the main frame's world-drawn hooks: a {@code renderWorld} they call is the main view's. */
    public static void inMainFrame(Runnable hooks) {
        mainFrameDepth++;
        try {
            hooks.run();
        } finally {
            mainFrameDepth--;
        }
    }

    /** True when a view was drawn. */
    public static boolean renderWorld(float partialTicks) {
        if (mainFrameDepth > 0 || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return false;
        var mc = net.minecraft.client.Minecraft.getInstance();
        var camera = mc.getCameraEntity();
        if (camera == null) camera = mc.player;
        if (camera == null) return false;
        com.mojang.blaze3d.pipeline.RenderTarget target = BoundGlTarget.current();
        // a mod that wrote a picture's size draws into a corner of the game's own framebuffer and copies it out
        if (target == null && dev.modding.legacyconnector.client.LegacyDisplaySize.written()) target = mc.getMainRenderTarget();
        if (target == null) return false;
        return dev.modding.legacyconnector.client.LegacyDisplaySize.renderWorld(camera, partialTicks, target);
    }
}

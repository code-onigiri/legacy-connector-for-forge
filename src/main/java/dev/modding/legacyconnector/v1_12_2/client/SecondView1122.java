package dev.modding.legacyconnector.v1_12_2.client;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderGlobal;

/**
 * 1.12.2's {@code EntityRenderer.renderWorld} as a second view: the render view entity's view into the framebuffer legacy code bound
 * ({@link SecondWorldView#renderWorld}). Like 1.12's frame it first runs the game's {@code RenderGlobal.setupTerrain}, so a mod that hooks it
 * for its own view (SecurityCraft's camera feeds) does its part there. When the mod has filled {@code renderInfos} with the chunks it chose,
 * the view draws those: the game's sections for chunks of the game's grid and for the mod's own chunks at places inside it, and the mod's
 * own chunks are represented by the native Forge 1.20.1 section grid when they overlap it. The level renderer then performs its native section
 * selection and compilation for this camera.
 */
public final class SecondView1122 {
    private static int frame;
    private static boolean failureLogged;

    private SecondView1122() {}

    public static void renderWorld(float partialTicks) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var camera = mc.getCameraEntity();
        if (camera == null) camera = mc.player;
        RenderGlobal global = RenderGlobal.mcc$instance();
        try {
            var viewEntity = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getRenderViewEntity();
            var frustum = new legacyconnector.v1_12_2.net.minecraft.client.renderer.culling.Frustum();
            if (viewEntity != null) global.setupTerrain(viewEntity, partialTicks, frustum, frame++, mc.player != null && mc.player.isSpectator());
        } catch (RuntimeException e) {
            if (!failureLogged) {
                failureLogged = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/SecondView").warn("A mod's terrain setup for a second view failed", e);
            }
        }
        dev.modding.legacyconnector.client.LegacyDisplaySize.renderWorld(camera, partialTicks,
                legacyconnector.v1_12_2.net.minecraft.client.shader.Framebuffer.mcc$boundTarget());
    }
}

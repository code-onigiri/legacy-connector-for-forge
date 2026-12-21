package dev.modding.legacyconnector.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

/**
 * Terrain for a second view of the world that legacy code draws itself: the far end of a portal drawn inside the portal's stencil
 * (iChunUtil's world portals, used by Portal Gun), a mirror, a camera screen. Such code calls the chunk passes of a world renderer of its
 * own (a 1.12 {@code RenderGlobal} subclass: {@code setupTerrain}, then {@code renderBlockLayer} per layer; 1.7.10's {@code sortAndRender})
 * after loading its own camera into the GL matrices. The chunks belong to the modern level renderer, so each pass draws that layer's
 * sections with the legacy camera: the model-view and projection the legacy code holds now, seen from the view entity's position.
 *
 * <p>Only sections the frame's own camera found visible are drawn (the vanilla and Sodium visibility lists), so a view facing away from
 * the player can lack terrain outside the player's view. The game's own world renderer instance never comes here: the modern renderer
 * has drawn its passes already.
 */
public final class SecondWorldView {
    /** Block layers in 1.12's order ({@code BlockRenderLayer}): solid, cutout mipped, cutout, translucent. */
    public static final int SOLID = 0, CUTOUT_MIPPED = 1, CUTOUT = 2, TRANSLUCENT = 3;

    private static boolean drawing;
    private static boolean failureLogged;

    private SecondWorldView() {}

    /**
     * Draws one block layer of the client level as seen by {@code camera} (its position interpolated by {@code partialTicks}) under the
     * legacy matrices. Returns the number of layers drawn (0 when there is nothing to draw with: no level, another world, no legacy frame).
     */
    public static int drawLayer(int layer, Entity camera, double partialTicks) {
        if (!RenderSystem.isOnRenderThread() || drawing || camera == null) return 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.levelRenderer == null || camera.level() != mc.level) return 0;
        RenderType type = switch (layer) {
            case SOLID -> RenderType.solid();
            case CUTOUT_MIPPED -> RenderType.cutoutMipped();
            case CUTOUT -> RenderType.cutout();
            case TRANSLUCENT -> RenderType.translucent();
            default -> null;
        };
        if (type == null) return 0;
        // what the legacy code drew before this pass (the stencil mask of the portal) reaches the target first
        dev.modding.legacyconnector.v1_7_10.client.RenderContext.flushPending();
        Matrix4f modelView = new Matrix4f(), projection = new Matrix4f();
        if (!dev.modding.legacyconnector.v1_7_10.client.RenderContext.legacyViewMatrices(modelView, projection)) return 0;
        double x = Mth.lerp(partialTicks, camera.xOld, camera.getX());
        double y = Mth.lerp(partialTicks, camera.yOld, camera.getY());
        double z = Mth.lerp(partialTicks, camera.zOld, camera.getZ());
        drawing = true;
        try {
            com.mojang.blaze3d.vertex.PoseStack ps = new com.mojang.blaze3d.vertex.PoseStack();
            ps.last().pose().set(modelView);
            var m = dev.modding.legacyconnector.core.util.SrgReflect.method(net.minecraft.client.renderer.LevelRenderer.class, "renderChunkLayer",
                    RenderType.class, com.mojang.blaze3d.vertex.PoseStack.class, double.class, double.class, double.class, Matrix4f.class);
            m.setAccessible(true);
            m.invoke(mc.levelRenderer, type, ps, x, y, z, projection);
            return 1;
        } catch (Exception e) {
            if (!failureLogged) {
                failureLogged = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/SecondView").warn("A legacy second world view could not draw its terrain", e);
            }
            return 0;
        } finally {
            drawing = false;
        }
    }
}

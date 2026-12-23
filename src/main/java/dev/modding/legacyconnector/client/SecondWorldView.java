package dev.modding.legacyconnector.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Rendering a legacy renderer's second world view with Forge 1.20.1's own level renderer. */
public final class SecondWorldView {
    public static final int SOLID = 0, CUTOUT_MIPPED = 1, CUTOUT = 2, TRANSLUCENT = 3;
    private static boolean drawing, wholeView, failureLogged;
    private static Camera viewCamera;
    private static RenderTarget activeTarget;
    private static final java.util.List<SectionDirtyListener> DIRTY_LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final long[] DIRTY_CALLS = new long[2];

    private SecondWorldView() {}

    public interface ModView {
        boolean collect(Vec3 camera, Frustum frustum);
    }

    public interface SectionDirtyListener {
        void sectionDirty(int sectionX, int sectionY, int sectionZ, boolean immediate);
    }

    public static boolean drawingWholeView() { return wholeView; }
    public static Camera viewCamera() { return viewCamera; }
    public static RenderTarget activeTarget() { return activeTarget; }

    public static void addSectionDirtyListener(SectionDirtyListener listener) {
        if (!DIRTY_LISTENERS.contains(listener)) DIRTY_LISTENERS.add(listener);
    }

    public static long[] sectionDirtyCalls() { return DIRTY_CALLS.clone(); }
    public static void sectionDirty(int x, int y, int z, boolean immediate) { sectionDirty(x, y, z, immediate, false); }
    public static void sectionDirty(int x, int y, int z, boolean immediate, boolean fromSodium) {
        DIRTY_CALLS[fromSodium ? 1 : 0]++;
        for (SectionDirtyListener listener : DIRTY_LISTENERS) {
            try {
                listener.sectionDirty(x, y, z, immediate);
            } catch (RuntimeException e) {
                logOnce("A legacy renderer failed to hear a changed section", e);
            }
        }
    }

    /** Draw one block layer under the legacy renderer's current matrices. */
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
        dev.modding.legacyconnector.v1_7_10.client.RenderContext.flushPending();
        Matrix4f modelView = new Matrix4f(), projection = new Matrix4f();
        if (!dev.modding.legacyconnector.v1_7_10.client.RenderContext.legacyViewMatrices(modelView, projection)) return 0;
        double x = net.minecraft.util.Mth.lerp(partialTicks, camera.xOld, camera.getX());
        double y = net.minecraft.util.Mth.lerp(partialTicks, camera.yOld, camera.getY());
        double z = net.minecraft.util.Mth.lerp(partialTicks, camera.zOld, camera.getZ());
        drawing = true;
        try {
            PoseStack pose = new PoseStack();
            pose.last().pose().set(modelView);
            var method = dev.modding.legacyconnector.core.util.SrgReflect.method(net.minecraft.client.renderer.LevelRenderer.class,
                    "renderChunkLayer", RenderType.class, PoseStack.class, double.class, double.class, double.class, Matrix4f.class);
            method.setAccessible(true);
            method.invoke(mc.levelRenderer, type, pose, x, y, z, projection);
            return 1;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce("A legacy second world view could not draw its terrain", e);
            return 0;
        } finally {
            drawing = false;
        }
    }

    /** Draws a whole level from a legacy view entity into a bound framebuffer. */
    public static boolean renderWorld(Entity entity, float partialTick, RenderTarget target) {
        return renderWorld(entity, partialTick, target, null);
    }

    public static boolean renderWorld(Entity entity, float partialTick, RenderTarget target, ModView modView) {
        if (!RenderSystem.isOnRenderThread() || drawing || wholeView || entity == null || target == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.levelRenderer == null || entity.level() != mc.level) return false;

        Camera camera = new Camera();
        var access = (dev.modding.legacyconnector.mixin.CameraSecondViewAccess) (Object) camera;
        access.legacyconnector$eyeHeight(entity.getEyeHeight());
        access.legacyconnector$eyeHeightOld(entity.getEyeHeight());
        camera.setup(mc.level, entity, false, false, partialTick);
        float far = mc.options.getEffectiveRenderDistance() * 16.0F;
        Matrix4f projection = new Matrix4f().setPerspective((float) Math.toRadians(mc.options.fov().get()),
                (float) target.width / Math.max(1, target.height), 0.05F, far * 4.0F);
        PoseStack pose = new PoseStack();
        var renderer = mc.levelRenderer;
        var rendererAccess = (dev.modding.legacyconnector.mixin.LevelRendererSecondViewAccess) (Object) renderer;
        Frustum oldFrustum = rendererAccess.legacyconnector$cullingFrustum();
        double oldX = rendererAccess.legacyconnector$xTransparentOld();
        double oldY = rendererAccess.legacyconnector$yTransparentOld();
        double oldZ = rendererAccess.legacyconnector$zTransparentOld();
        Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var oldSorting = RenderSystem.getVertexSorting();
        boolean depthWrites = org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
        RenderTarget oldTarget = activeTarget;
        wholeView = true;
        viewCamera = camera;
        activeTarget = target;
        try {
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(projection, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);
            renderer.prepareCullFrustum(pose, camera.getPosition(), projection);
            var frustum = rendererAccess.legacyconnector$cullingFrustum();
            if (modView != null) modView.collect(camera.getPosition(), frustum);
            Vec3 position = camera.getPosition();
            rendererAccess.legacyconnector$xTransparentOld(position.x);
            rendererAccess.legacyconnector$yTransparentOld(position.y);
            rendererAccess.legacyconnector$zTransparentOld(position.z);
            renderer.renderLevel(pose, partialTick, System.nanoTime(), false, camera, mc.gameRenderer, mc.gameRenderer.lightTexture(), projection);
            return true;
        } catch (RuntimeException | LinkageError e) {
            logOnce("A legacy second world view could not be drawn", e);
            return false;
        } finally {
            wholeView = false;
            viewCamera = null;
            activeTarget = oldTarget;
            rendererAccess.legacyconnector$cullingFrustum(oldFrustum);
            rendererAccess.legacyconnector$xTransparentOld(oldX);
            rendererAccess.legacyconnector$yTransparentOld(oldY);
            rendererAccess.legacyconnector$zTransparentOld(oldZ);
            RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
            RenderSystem.depthMask(depthWrites);
            target.bindWrite(true);
        }
    }

    private static void logOnce(String message, Throwable e) {
        if (!failureLogged) {
            failureLogged = true;
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/SecondView").warn(message, e);
        }
    }

    /** The native 1.20.1 section at a block origin, or null outside the current view area. */
    public static net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk gameSectionAt(int x, int y, int z) {
        var renderer = Minecraft.getInstance().levelRenderer;
        if (renderer == null) return null;
        var area = ((dev.modding.legacyconnector.mixin.LevelRendererSecondViewAccess) (Object) renderer).legacyconnector$viewArea();
        if (area == null) return null;
        for (var section : area.chunks) {
            if (section != null && section.getOrigin().getX() == x && section.getOrigin().getY() == y && section.getOrigin().getZ() == z) return section;
        }
        return null;
    }

    public static net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.CompiledChunk gameCompiledAt(int x, int y, int z) {
        var section = gameSectionAt(x, y, z);
        return section == null ? null : section.getCompiledChunk();
    }

    public static void probeBlockEntity(net.minecraft.world.level.block.entity.BlockEntity be, PoseStack pose) {}
    public static void probeFlush(RenderType type) {}
}

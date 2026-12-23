package dev.modding.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import legacyconnector.v1_7_10.net.minecraft.util.Vec3;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.DrawBlockHighlightEvent;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderWorldLastEvent;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;

/**
 * World-render events for legacy mods: {@link RenderWorldLastEvent} once the level is drawn (overlays draw in world space
 * relative to the camera, as 1.7.10 code did with {@code RenderManager.renderPosX}) and {@link DrawBlockHighlightEvent}.
 */
public final class RenderEvents1710 {
    private RenderEvents1710() {}

    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(RenderEvents1710::onStage);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(RenderEvents1710::onHighlight);
        // legacy code reads the movement keys as plain fields of thePlayer.movementInput: mirror them before the client tick handlers run
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, (net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            var local = Minecraft.getInstance().player;
            if (local != null && EntityBridge.wrap(local) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP sp) {
                sp.mcc$unpinEye();
                sp.mcc$syncInput();
            }
        });
    }

    private static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            LegacyDimensionEffects.lowerSky(e);
            legacyconnector.v1_7_10.net.minecraft.client.renderer.ActiveRenderInfo.mcc$update(e.getCamera().getYRot(), e.getCamera().getXRot());
            var window = Minecraft.getInstance().getWindow();
            legacyconnector.v1_7_10.net.minecraft.client.renderer.ActiveRenderInfo.mcc$updateMatrices(
                    e.getPoseStack().last().pose(), e.getProjectionMatrix(), window.getWidth(), window.getHeight());
            legacyconnector.v1_7_10.net.minecraft.util.Timer.mcc$frame(e.getPartialTick());
            legacyconnector.v1_7_10.net.minecraft.client.Minecraft.debugFPS = Minecraft.getInstance().getFps();
            // the camera, as 1.7.10 cached it every frame: legacy code draws world-space things relative to these (Fisk's
            // Heroes' tentacles, beams and trails were drawn as far from the player as the player is from the world origin)
            var cam = e.getCamera().getPosition();
            pinEye(e.getCamera(), e.getPartialTick());
            RenderManager.renderPosX = cam.x;
            RenderManager.renderPosY = cam.y;
            RenderManager.renderPosZ = cam.z;
            LegacyEntityRenderer.updateRenderManager(cam, null);
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerX = cam.x;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerY = cam.y;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerZ = cam.z;
        }
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES && CoremodSites.Client.BEFORE_PARTICLES.listed()) CoremodClientSites.worldStage(e);
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (!legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS.mcc$hasListeners(RenderWorldLastEvent.class)) {
            unpinEye();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        var cam = e.getCamera().getPosition();
        var origin = legacyOrigin(e.getCamera(), e.getPartialTick());
        RenderManager.renderPosX = origin.x;
        RenderManager.renderPosY = origin.y;
        RenderManager.renderPosZ = origin.z;
        var buffers = mc.renderBuffers().bufferSource();
        // Camera-relative and turned to the camera: at this stage neither the pose stack nor RenderSystem's model-view matrix
        // holds the camera rotation (only the event's model-view does), so everything legacy code drew here was unrotated
        // (Thaumcraft's particles and beams appeared turned by the camera's pitch and yaw, away from where they belong).
        var pose = dev.modding.legacyconnector.v1_7_10.client.RenderContext.stagePose(e.getPoseStack().last().pose());
        if (origin != cam) pose.translate(origin.x - cam.x, origin.y - cam.y, origin.z - cam.z);
        RenderContext.beginWorld(pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        RenderContext.disableLightmap();
        try {
            legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new RenderWorldLastEvent(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().renderGlobal,
                    e.getPartialTick()));
        } catch (RuntimeException | LinkageError ex) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("A RenderWorldLastEvent handler failed: {}", ex.toString());
        } finally {
            RenderContext.end();
            buffers.endBatch();
            unpinEye();
        }
    }

    /**
     * Where 1.7.10's world drawing had its origin: the viewing player's interpolated position (its posY is the eye), also in third person,
     * where the camera stands behind it. Handlers that offset by the player's position instead of RenderManager's (most of them) drew
     * everything shifted by the camera's distance in F5. In first person this is the camera.
     */
    public static net.minecraft.world.phys.Vec3 legacyOrigin(net.minecraft.client.Camera camera, float partial) {
        var cam = camera.getPosition();
        var local = Minecraft.getInstance().player;
        if (!camera.isDetached() || local == null || camera.getEntity() != local) return cam;
        return new net.minecraft.world.phys.Vec3(net.minecraft.util.Mth.lerp(partial, local.xo, local.getX()),
                net.minecraft.util.Mth.lerp(partial, local.yo, local.getY()) + local.getEyeHeight(), net.minecraft.util.Mth.lerp(partial, local.zo, local.getZ()));
    }

    /**
     * The local player's legacy posY at the camera's real eye for this frame's world render (EntityPlayerSP.mcc$pinEye): in first person the
     * camera's own smoothed eye height, otherwise the player's. One place for every legacy renderer that works from the player's posY.
     */
    private static void pinEye(net.minecraft.client.Camera camera, float partial) {
        var local = Minecraft.getInstance().player;
        if (local == null || !(EntityBridge.wrap(local) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP sp)) return;
        double eye = camera.getEntity() == local && !camera.isDetached()
                ? camera.getPosition().y - net.minecraft.util.Mth.lerp(partial, local.yOld, local.getY())
                : local.getEyeHeight();
        if (eye > 0.05 && eye < 4.0) sp.mcc$pinEye(eye);
    }

    /** Back to 1.7.10's fixed eye level for game logic (also before every client tick, in case a frame ended early). */
    static void unpinEye() {
        var local = Minecraft.getInstance().player;
        if (local != null && EntityBridge.wrap(local) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP sp) sp.mcc$unpinEye();
    }

    private static void onHighlight(RenderHighlightEvent.Block e) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(e.getTarget().getBlockPos()).getBlock() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter b
                && b.hidesOutline(level, e.getTarget().getBlockPos())) {
            e.setCanceled(true); // an aura node is targetable but has no outline, as in 1.7.10
        }
        if (!legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS.mcc$hasListeners(DrawBlockHighlightEvent.class) || Minecraft.getInstance().player == null) return;
        var hit = e.getTarget();
        var pos = hit.getBlockPos();
        var at = hit.getLocation();
        MovingObjectPosition target = new MovingObjectPosition(pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().get3DDataValue(),
                Vec3.createVectorHelper(at.x, at.y, at.z));
        EntityPlayer player = (EntityPlayer) EntityBridge.wrap(Minecraft.getInstance().player);
        ItemStack held = ItemStack.mcc$wrap(Minecraft.getInstance().player.getMainHandItem());
        var legacy = new DrawBlockHighlightEvent(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().renderGlobal, player, target, 0, held,
                net.minecraft.client.Minecraft.getInstance().getFrameTime());
        // Handlers draw in world space relative to the camera (Thaumcraft's goggles show the aspects of a jar or crucible
        // over it): without a render context their drawing went nowhere.
        var cam = e.getCamera().getPosition();
        RenderManager.renderPosX = cam.x;
        RenderManager.renderPosY = cam.y;
        RenderManager.renderPosZ = cam.z;
        // The last block entity's batch is usually still pending here. A handler changes the real GL state first (Thermal Dynamics' cover and
        // servo previews switch the depth mask off) and its first draw then flushed that batch under it: strongboxes turned see-through (#311)
        if (e.getMultiBufferSource() instanceof net.minecraft.client.renderer.MultiBufferSource.BufferSource pending) pending.endLastBatch();
        RenderContext.beginWorld(e.getPoseStack(), e.getMultiBufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        RenderContext.disableLightmap();
        try {
            if (legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(legacy)) e.setCanceled(true);
        } catch (RuntimeException | LinkageError ex) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("A DrawBlockHighlightEvent handler failed: {}", ex.toString());
        } finally {
            RenderContext.end();
        }
    }
}

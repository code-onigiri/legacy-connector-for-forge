package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import net.minecraft.client.Minecraft;
import dev.modding.legacyconnector.v1_7_10.client.RenderContext;

/**
 * What {@link RenderManager} answers for an entity no legacy renderer is registered for (1.7.10 mapped every vanilla entity to
 * its renderer, and Entity itself to a fallback, so lookups never failed): the modern entity behind the legacy one, drawn by
 * the modern renderer in the current legacy pose (a vanilla entity without one, made without a world, through one made for drawing). Mods draw entities this way inside their own renderers.
 */
public class RenderModernEntity extends Render {
    public static final RenderModernEntity INSTANCE = new RenderModernEntity();
    private static final java.util.Set<net.minecraft.world.entity.EntityType<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        var pose = RenderContext.pose();
        var modern = entity == null ? null : entity.mcc$entity;
        // a vanilla entity made without a world, only to be drawn: 1.7.10's renderers read its fields and needed no world
        if (pose != null && entity != null && modern == null) {
            modern = dev.modding.legacyconnector.v1_7_10.client.DrawOnly1710.of(entity);
            if (modern == null) {
                Render projectile = RenderManager.mcc$projectileRenderer(entity.getClass());
                if (projectile != null) projectile.doRender(entity, x, y, z, yaw, partialTicks);
                return;
            }
            var offset = dev.modding.legacyconnector.v1_7_10.client.DrawOnly1710.offset(entity);
            x += offset.x;
            y += offset.y;
            z += offset.z;
        }
        // a hosted legacy entity is drawn by its own legacy renderer or not at all (drawing the host would come back here)
        if (pose == null || modern == null || modern instanceof dev.modding.legacyconnector.v1_7_10.entity.LegacyHost) return;
        try {
            Minecraft.getInstance().getEntityRenderDispatcher().render(modern, x, y, z, yaw, partialTicks, pose, RenderContext.buffers(), RenderContext.light());
        } catch (RuntimeException e) {
            // an entity a mod built only for drawing may lack what its modern renderer reads; draw nothing, as before (logged once per type)
            if (FAILED.add(modern.getType())) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("The modern renderer of {} failed for a legacy-drawn entity; it is not drawn: {}", modern.getType(), e.toString());
            }
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}

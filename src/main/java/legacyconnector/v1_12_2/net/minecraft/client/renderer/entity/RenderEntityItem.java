package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity;

import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderItem;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureMap;
import legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import dev.modding.legacyconnector.v1_12_2.client.LegacyEntityRenderer1122;

/**
 * 1.12.2 dropped-item renderer. The item is drawn by the modern item entity renderer (bobbing, spinning and the copies of a stack are
 * the game's own), at the legacy matrix; mods extend it for pedestals and floating items.
 */
public class RenderEntityItem extends Render<EntityItem> {
    private final RenderItem itemRenderer;
    private final Random random = new Random();

    public RenderEntityItem(RenderManager renderManagerIn, RenderItem itemRendererIn) {
        super(renderManagerIn);
        this.itemRenderer = itemRendererIn;
        this.shadowSize = 0.15F;
        this.shadowOpaque = 0.75F;
    }

    /** How many copies 1.12 drew of a stack of this size. */
    protected int getModelCount(ItemStack stack) {
        int count = stack.getCount();
        var countSite = dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122.ITEM_ENTITY_COUNT; // coremod hook site (no-op unless listed)
        if (countSite.listed() && countSite.active()) {
            Object[] answer = countSite.answer(stack);
            if (answer != null && answer[0] instanceof Integer n) count = n;
        }
        if (count > 48) return 5;
        if (count > 32) return 4;
        if (count > 16) return 3;
        return count > 1 ? 2 : 1;
    }

    @Override
    public void doRender(EntityItem entity, double x, double y, double z, float entityYaw, float partialTicks) {
        var host = entity.mcc$entity != null ? entity.mcc$entity : mcc$worldless(entity);
        boolean bob = shouldBob(), spread = shouldSpreadItems();
        if (host != null && (!bob || !spread)) {
            // a subclass that keeps the item still or its copies together (a display, a pedestal): the modern renderer always does both
            mcc$drawStill(entity, host, x, y, z, partialTicks, bob, spread);
        } else if (host != null && !(host instanceof net.minecraft.world.entity.item.ItemEntity)) {
            // a mod's subclass: the game's item renderer draws a stand-in with its stack, age and bob phase
            var shown = new net.minecraft.world.entity.item.ItemEntity(host.level(), host.getX(), host.getY(), host.getZ(), entity.mcc$modernStack().copy());
            shown.setId(host.getId());
            shown.bobOffs = EntityItem.mcc$get$hoverStart(entity);
            dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(shown, EntityItem.mcc$get$age(entity));
            LegacyEntityRenderer1122.drawModern(shown, x, y, z, entityYaw, partialTicks);
        } else if (host != null) {
            LegacyEntityRenderer1122.drawModern(host, x, y, z, entityYaw, partialTicks);
        }
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    /** Stand-ins of item entities a mod made without a world, see {@link #mcc$worldless}. */
    private static final java.util.Map<EntityItem, net.minecraft.world.entity.item.ItemEntity> MCC_WORLDLESS = new java.util.WeakHashMap<>();

    /**
     * A mod's item entity that has no modern one behind it: {@code new EntityItem(mc.theWorld, 0, 0, 0, stack)} in a renderer's constructor, which runs
     * before a world is open. The renderer never asked for the entity's world, so it drew; here the game's renderer gets an item entity of the open
     * world with the same stack, age and bob phase.
     */
    private static net.minecraft.world.entity.Entity mcc$worldless(EntityItem entity) {
        // (through Object: verifying this class must not load the client's level class, a dedicated server refuses it)
        net.minecraft.world.level.Level level = (net.minecraft.world.level.Level) (Object) net.minecraft.client.Minecraft.getInstance().level;
        var stack = entity.mcc$modernStack();
        if (level == null || stack == null || stack.isEmpty()) return null;
        var shown = MCC_WORLDLESS.get(entity);
        if (shown == null || shown.level() != level) {
            shown = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, stack);
            MCC_WORLDLESS.put(entity, shown);
        }
        shown.setItem(stack);
        shown.bobOffs = EntityItem.mcc$get$hoverStart(entity);
        dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(shown, EntityItem.mcc$get$age(entity));
        return shown;
    }

    /**
     * 1.12's drawing of a dropped stack (transformModelCount): lifted by its ground scale, bobbing only when {@link #shouldBob}, turning
     * with its age, the copies of a stack spread only when {@link #shouldSpreadItems} (else one model stands for them all).
     */
    private void mcc$drawStill(EntityItem entity, net.minecraft.world.entity.Entity host, double x, double y, double z, float partialTicks, boolean bob, boolean spread) {
        var pose = dev.modding.legacyconnector.v1_7_10.client.RenderContext.pose();
        var buffers = dev.modding.legacyconnector.v1_7_10.client.RenderContext.buffers();
        net.minecraft.world.item.ItemStack stack = entity.mcc$modernStack();
        if (pose == null || buffers == null || stack == null || stack.isEmpty()) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        var items = mc.getItemRenderer();
        var level = host.level();
        var model = items.getModel(stack, level, null, host.getId());
        int light = dev.modding.legacyconnector.v1_7_10.client.RenderContext.vertexLight();
        float age = EntityItem.mcc$get$age(entity) + partialTicks, hover = EntityItem.mcc$get$hoverStart(entity);
        float lift = bob ? net.minecraft.util.Mth.sin(age / 10.0F + hover) * 0.1F + 0.1F : 0.0F;
        float groundScale = model.getTransforms().getTransform(net.minecraft.world.item.ItemDisplayContext.GROUND).scale.y();
        pose.pushPose();
        try {
            pose.translate(x, y + lift + 0.25F * groundScale, z);
            pose.mulPose(com.mojang.math.Axis.YP.rotation(age / 20.0F + hover));
            items.render(stack, net.minecraft.world.item.ItemDisplayContext.GROUND, false, pose, buffers, light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, model);
        } catch (RuntimeException e) {
            dev.modding.legacyconnector.v1_12_2.client.RenderErrors1122.report("drawing a still dropped item", e);
        } finally {
            pose.popPose();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityItem entity) {
        return TextureMap.LOCATION_BLOCKS_TEXTURE;
    }

    public boolean shouldSpreadItems() {
        return true;
    }

    public boolean shouldBob() {
        return true;
    }
}

package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBase;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.v1_7_10.client.RenderContext;

/**
 * Legacy living-entity renderer: sets up the 1.7.10 model space (body rotation, the -1 scale flip, the 1.5 block
 * model offset), feeds the model the interpolated animation values and renders it plus its render passes.
 */
public abstract class RendererLivingEntity extends Render {
    /** Forge 1.7.10: how far name tags show (mods hide or extend them). */
    public static float NAME_TAG_RANGE = 64.0F;
    public static float NAME_TAG_RANGE_SNEAK = 32.0F;
    private static final legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation GLINT = new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation("textures/misc/enchanted_item_glint.png");
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    protected ModelBase mainModel;
    protected ModelBase renderPassModel;

    public RendererLivingEntity(ModelBase model, float shadowSize) {
        this.mainModel = model;
        this.shadowSize = shadowSize;
    }

    public void setRenderPassModel(ModelBase model) {
        this.renderPassModel = model;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        doRender((EntityLivingBase) entity, x, y, z, yaw, partialTicks);
    }

    public void doRender(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks) {
        LivingEntity m = entity.mcc$entity instanceof LivingEntity l ? l : null;
        if (m == null) return;
        if (mainModel == null) {
            // A vanilla renderer the shim has no model for (a mod extends it): nothing can be drawn, but the game goes on.
            if (WARNED.add(getClass().getName())) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("The entity renderer {} has no model (its vanilla base class is not ported)", getClass().getName());
            return;
        }
        RenderContext.push();
        try {
            mainModel.onGround = renderSwingProgress(entity, partialTicks);
            if (renderPassModel != null) renderPassModel.onGround = mainModel.onGround;
            mainModel.isRiding = m.isPassenger() && (m.getVehicle() == null || m.getVehicle().shouldRiderSit());
            mainModel.isChild = m.isBaby();
            if (renderPassModel != null) {
                renderPassModel.isRiding = mainModel.isRiding;
                renderPassModel.isChild = mainModel.isChild;
            }
            float bodyYaw = Mth.rotLerp(partialTicks, m.yBodyRotO, m.yBodyRot);
            float headYaw = Mth.rotLerp(partialTicks, m.yHeadRotO, m.yHeadRot);
            float pitch = Mth.lerp(partialTicks, m.xRotO, m.getXRot());
            renderLivingAt(entity, x, y, z);
            float age = handleRotationFloat(entity, partialTicks);
            rotateCorpse(entity, age, bodyYaw, partialTicks);
            float scale = 0.0625F;
            RenderContext.scale(-1.0F, -1.0F, 1.0F);
            preRenderCallback(entity, partialTicks);
            RenderContext.translate(0.0F, -24.0F * scale - 0.0078125F, 0.0F);
            float swingAmount = m.walkAnimation.speed(partialTicks);
            float swing = m.walkAnimation.position(partialTicks);
            if (m.isBaby()) swing *= 3.0F;
            if (swingAmount > 1.0F) swingAmount = 1.0F;
            mainModel.setLivingAnimations(entity, swing, swingAmount, partialTicks);
            renderModel(entity, swing, swingAmount, age, headYaw - bodyYaw, pitch, scale);
            for (int pass = 0; pass < 4; pass++) {
                int result = shouldRenderPass(entity, pass, partialTicks);
                if (result > 0 && renderPassModel != null) {
                    renderPassModel.setLivingAnimations(entity, swing, swingAmount, partialTicks);
                    renderPassModel.render(entity, swing, swingAmount, age, headYaw - bodyYaw, pitch, scale);
                    // 1.7.10 reads the result as flags: 15 in the low bits = draw the pass again with the enchantment glint,
                    // 16 in the high nibble = func_82408_c (colour/overlay hook) and one more draw
                    if ((result & 240) == 16) {
                        func_82408_c(entity, pass, partialTicks);
                        renderPassModel.render(entity, swing, swingAmount, age, headYaw - bodyYaw, pitch, scale);
                    }
                    if ((result & 15) == 15) renderPassGlint(entity, swing, swingAmount, age, headYaw - bodyYaw, pitch, scale);
                }
            }
            renderEquippedItems(entity, partialTicks);
        } finally {
            RenderContext.pop();
        }
        passSpecialRender(entity, x, y, z);
    }

    /** 1.7.10's glint: the pass model drawn twice more with the scrolling enchantment texture, additive, depth EQUAL. */
    private void renderPassGlint(EntityLivingBase entity, float swing, float swingAmount, float age, float headYaw, float pitch, float scale) {
        float t = (entity.mcc$entity == null ? 0 : entity.mcc$entity.tickCount) + 0.0F;
        bindTexture(GLINT);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glEnable(3042);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor4f(0.5F, 0.5F, 0.5F, 1.0F);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthFunc(514);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthMask(false);
        for (int k = 0; k < 2; k++) {
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDisable(2896);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glBlendFunc(768, 1);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glMatrixMode(5890);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glLoadIdentity();
            RenderContext.scale(0.33333334F, 0.33333334F, 0.33333334F);
            RenderContext.rotate(30.0F - k * 60.0F, 0.0F, 0.0F, 1.0F);
            RenderContext.translate(0.0F, t * (0.001F + k * 0.003F) * 20.0F, 0.0F);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glMatrixMode(5888);
            renderPassModel.render(entity, swing, swingAmount, age, headYaw, pitch, scale);
        }
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glMatrixMode(5890);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glLoadIdentity();
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glMatrixMode(5888);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glEnable(2896);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glBlendFunc(770, 771);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthMask(true);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthFunc(515);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDisable(3042);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    protected void renderModel(EntityLivingBase entity, float swing, float swingAmount, float age, float headYaw, float pitch, float scale) {
        bindEntityTexture(entity);
        if (!entity.isInvisible()) mainModel.render(entity, swing, swingAmount, age, headYaw, pitch, scale);
    }

    protected void renderLivingAt(EntityLivingBase entity, double x, double y, double z) {
        RenderContext.translate(x, y, z);
    }

    /** Draws a name tag above the entity, offset (scoreboard lines under player names). */
    protected void renderOffsetLivingLabel(EntityLivingBase entity, double x, double y, double z, String text, float scale, double distance) {
        renderLivingLabel(entity, text, x, y, z, 64);
    }

    protected void rotateCorpse(EntityLivingBase entity, float age, float bodyYaw, float partialTicks) {
        RenderContext.rotate(180.0F - bodyYaw, 0.0F, 1.0F, 0.0F);
        int deathTime = entity.mcc$entity instanceof LivingEntity l ? l.deathTime : 0;
        if (deathTime > 0) {
            float f = (deathTime + partialTicks - 1.0F) / 20.0F * 1.6F;
            f = Math.min(1.0F, (float) Math.sqrt(f));
            RenderContext.rotate(f * getDeathMaxRotation(entity), 0.0F, 0.0F, 1.0F);
        }
    }

    protected float renderSwingProgress(EntityLivingBase entity, float partialTicks) {
        return entity.mcc$entity instanceof LivingEntity l ? l.getAttackAnim(partialTicks) : 0.0F;
    }

    protected float handleRotationFloat(EntityLivingBase entity, float partialTicks) {
        return (entity.mcc$entity == null ? 0 : entity.mcc$entity.tickCount) + partialTicks;
    }

    protected void renderEquippedItems(EntityLivingBase entity, float partialTicks) {
    }

    /**
     * Draws the arrows stuck in the entity (players call it from their equipped items): each at a random point of a random
     * box of the main model, pointing out of it (the same points every frame, seeded by the entity id).
     */
    protected void renderArrowsStuckInEntity(EntityLivingBase entity, float partialTicks) {
        int count = entity.getArrowCountInEntity();
        if (count <= 0 || mainModel == null || mainModel.boxList.isEmpty()) return;
        java.util.Random random = new java.util.Random(entity.getEntityId());
        bindTexture(RenderArrow.arrowTextures);
        for (int i = 0; i < count; ++i) {
            RenderContext.push();
            try {
                legacyconnector.v1_7_10.net.minecraft.client.model.ModelRenderer part = mainModel.getRandomModelBox(random);
                if (part.cubeList.isEmpty()) continue;
                var box = (legacyconnector.v1_7_10.net.minecraft.client.model.ModelBox) part.cubeList.get(random.nextInt(part.cubeList.size()));
                part.postRender(0.0625F);
                float fx = random.nextFloat(), fy = random.nextFloat(), fz = random.nextFloat();
                RenderContext.translate((box.posX1 + (box.posX2 - box.posX1) * fx) / 16.0F, (box.posY1 + (box.posY2 - box.posY1) * fy) / 16.0F,
                        (box.posZ1 + (box.posZ2 - box.posZ1) * fz) / 16.0F);
                fx = -(fx * 2.0F - 1.0F);
                fy = -(fy * 2.0F - 1.0F);
                fz = -(fz * 2.0F - 1.0F);
                float horizontal = (float) Math.sqrt(fx * fx + fz * fz);
                float yaw = (float) (Math.atan2(fx, fz) * 180.0D / Math.PI);
                float pitch = (float) (Math.atan2(fy, horizontal) * 180.0D / Math.PI);
                // as RenderArrow places an arrow with these angles at the box point
                RenderContext.rotate(yaw - 90.0F, 0.0F, 1.0F, 0.0F);
                RenderContext.rotate(pitch, 0.0F, 0.0F, 1.0F);
                RenderArrow.mcc$drawArrow();
            } finally {
                RenderContext.pop();
            }
        }
    }

    protected int inheritRenderPass(EntityLivingBase entity, int pass, float partialTicks) {
        return shouldRenderPass(entity, pass, partialTicks);
    }

    protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTicks) {
        return -1;
    }

    protected void func_82408_c(EntityLivingBase entity, int pass, float partialTicks) {
    }

    protected float getDeathMaxRotation(EntityLivingBase entity) {
        return 90.0F;
    }

    protected int getColorMultiplier(EntityLivingBase entity, float brightness, float partialTicks) {
        return 0;
    }

    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
    }

    /** Name tags are drawn by the modern renderer; preserve the legacy specials event and remember cancellation for its caller. */
    protected void passSpecialRender(EntityLivingBase entity, double x, double y, double z) {
        var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        mcc$tagHidden = bus.mcc$hasListeners(legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Specials.Pre.class)
                && bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Specials.Pre(entity, this, x, y, z))
                        ? entity : null;
        if (mcc$tagHidden == null && bus.mcc$hasListeners(legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Specials.Post.class)) {
            bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Specials.Post(entity, this, x, y, z));
        }
    }

    private static EntityLivingBase mcc$tagHidden;

    public static boolean mcc$takeTagHidden(LivingEntity entity) {
        EntityLivingBase hidden = mcc$tagHidden;
        mcc$tagHidden = null;
        return hidden != null && hidden.mcc$entity == entity;
    }

    /** 1.7.10 {@code func_110813_b}/{@code canRenderName}: whether the entity's name tag is drawn (HUD on, not the camera player, visible, not ridden). */
    protected boolean canRenderName(EntityLivingBase entity) {
        return entity != null && entity.mcc$entity != null && ClientView.canRenderName(entity.mcc$entity);
    }

    /**
     * Client-only code in its own class: passing {@code mc.player} (a LocalPlayer) as a Player makes the verifier load LocalPlayer with this
     * class, and 1.6.4 mods construct their renderers in preInit on dedicated servers too (Michael's World was skipped there).
     */
    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static final class ClientView {
        static boolean canRenderName(net.minecraft.world.entity.Entity e) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.options.hideGui) return false;
            return e != mc.getCameraEntity() && !e.isInvisibleTo(mc.player) && !e.isVehicle();
        }
    }
}

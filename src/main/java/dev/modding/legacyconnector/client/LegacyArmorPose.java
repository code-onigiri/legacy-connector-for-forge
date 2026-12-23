package dev.modding.legacyconnector.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

/**
 * Poses legacy armor like modern armor. 1.7.10 and 1.12.2 armor models work out their own part angles from the legacy rules, so they ignored
 * everything that moves the wearer's modern model: animation mods (a gun mod's aiming and reloading arms), modern crouching, and the slim arm.
 * Modern Minecraft's armor layer copies the wearer's model pose onto the armor model ({@code HumanoidModel.copyPropertiesTo}); this does the
 * same for legacy armor. While a legacy armor layer draws, it names the armor model's six main parts here, and each version's
 * {@code ModelRenderer} takes the position and rotation of the matching part of the wearer's modern model instead of its own. Parts a mod adds
 * as children follow their parent. On a player with slim arms the arm parts are also narrowed from the classic 4-pixel box to the slim 3 pixels,
 * kept against the body side. Render thread only.
 */
public final class LegacyArmorPose {
    private static final Object[] LEGACY = new Object[6];
    private static final ModelPart[] MODERN = new ModelPart[6];
    /** Where 1.7.10 to 1.12.2 pivoted the six parts sideways, in the order of {@link #begin}. */
    private static final float[] CLASSIC_X = {0.0F, 0.0F, -5.0F, 5.0F, -1.9F, 1.9F};
    private static boolean slim;
    private static boolean active;

    private LegacyArmorPose() {
    }

    /** The humanoid model the entity is drawn with this frame (already posed by the time its layers draw), or null. */
    public static HumanoidModel<?> modelOf(Entity entity) {
        if (entity == null) return null;
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        // a legacy mob is drawn by the layer's own renderer, whose modern model is never posed: that armor keeps its legacy pose
        if (renderer.getClass().getName().startsWith("dev.modding.legacyconnector.")) return null;
        return renderer instanceof LivingEntityRenderer<?, ?> living && living.getModel() instanceof HumanoidModel<?> humanoid ? humanoid : null;
    }

    /**
     * Starts drawing one armor piece: the legacy parts in the order head, body, right arm, left arm, right leg, left leg. Without a modern
     * humanoid model the legacy model keeps its own pose. {@link #end} must follow.
     */
    public static void begin(Entity wearer, HumanoidModel<?> modern, Object head, Object body, Object rightArm, Object leftArm, Object rightLeg, Object leftLeg) {
        end();
        if (modern == null) return;
        LEGACY[0] = head;
        LEGACY[1] = body;
        LEGACY[2] = rightArm;
        LEGACY[3] = leftArm;
        LEGACY[4] = rightLeg;
        LEGACY[5] = leftLeg;
        MODERN[0] = modern.head;
        MODERN[1] = modern.body;
        MODERN[2] = modern.rightArm;
        MODERN[3] = modern.leftArm;
        MODERN[4] = modern.rightLeg;
        MODERN[5] = modern.leftLeg;
        slim = wearer instanceof AbstractClientPlayer player && "slim".equals(player.getModelName());
        active = true;
    }

    public static void end() {
        if (!active) return;
        java.util.Arrays.fill(LEGACY, null);
        java.util.Arrays.fill(MODERN, null);
        active = false;
    }

    /**
     * Called by a legacy model part in place of its own transform: when the part is one of the named armor parts, applies the matching modern
     * part's pose (and the slim narrowing) and answers true. {@code ownX} is the legacy part's own rotationPointX.
     */
    public static boolean transform(Object part, PoseStack pose, float scale, float ownX) {
        if (!active || part == null) return false;
        int i = 0;
        while (i < 6 && LEGACY[i] != part) i++;
        if (i == 6) return false;
        ModelPart m = MODERN[i];
        pose.translate(sideways(i, m.x, ownX) * scale, m.y * scale, m.z * scale);
        if (m.xRot != 0 || m.yRot != 0 || m.zRot != 0) pose.mulPose(new Quaternionf().rotationZYX(m.zRot, m.yRot, m.xRot));
        if (m.xScale != 1.0F || m.yScale != 1.0F || m.zScale != 1.0F) pose.scale(m.xScale, m.yScale, m.zScale);
        if (slim && (i == 2 || i == 3)) {
            // the classic arm box spans x -3..1 (right) and -1..3 (left) around its pivot, the slim one -2..1 and -1..2
            float edge = (i == 2 ? 1.0F : -1.0F) * scale;
            pose.translate(edge, 0.0F, 0.0F);
            pose.scale(0.75F, 1.0F, 1.0F);
            pose.translate(-edge, 0.0F, 0.0F);
        }
        return true;
    }

    /**
     * The sideways place of part {@code i}. The legacy pose set it for the arms only; head, body and legs stayed where the model had put them. Armor
     * models whose leg part is an empty anchor in the middle, with the leg or boot boxes hung 1.9 to its side, got the wearer's 1.9 on top.
     * A model that copied the wearer's place already is not moved a second time.
     */
    static float sideways(int i, float modernX, float ownX) {
        return i == 2 || i == 3 || Math.abs(ownX - modernX) < 1.0E-3F ? modernX : modernX + (ownX - CLASSIC_X[i]);
    }
}

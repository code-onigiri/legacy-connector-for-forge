package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.modding.legacyconnector.api.LegacyVersion;
import dev.modding.legacyconnector.api.internal.InPlaceMods;

/**
 * The light of an inventory slot for legacy items. Up to 1.14.4 a slot had one pair of lights ({@code RenderHelper.enableGUIStandardItemLighting}) and
 * flat icons were drawn with lighting off; since 1.15 the shader always lights, from other directions. A surface facing the viewer gets 51 % where the old
 * lights gave 84 %, and a surface drawn with lighting off got the 40 % ambient light alone. (Blocks at the usual slot angle get nearly the same.)
 *
 * <p>Vertices therefore get, instead of their own normal, one that takes exactly the old brightness from the lights the slot is drawn with. That is per
 * vertex, so it does not depend on when, or batched with what, the item is flushed.</p>
 */
public final class SlotLight {
    private static final float AMBIENT = 0.4F, DIFFUSE = 0.6F; // light.glsl, and RenderHelper's two lights
    private static final Vector3f LEVEL0 = new Vector3f(0.2F, 1.0F, -0.7F).normalize(), LEVEL1 = new Vector3f(-0.2F, 1.0F, 0.7F).normalize();
    private static final Matrix4f OLD_GUI = new Matrix4f().rotateY((float) Math.toRadians(-30.0)).rotateX((float) Math.toRadians(165.0));
    private static final Vector3f OLD0 = OLD_GUI.transformDirection(new Vector3f(LEVEL0)), OLD1 = OLD_GUI.transformDirection(new Vector3f(LEVEL1));

    /** {@code Lighting.setupForFlatItems} and {@code setupFor3DItems}. */
    static final SlotLight FLAT = turned(new Matrix4f().rotationY((float) (-Math.PI / 8)).rotateX((float) (Math.PI * 3.0 / 4.0)));
    static final SlotLight BLOCK = turned(new Matrix4f().scaling(1.0F, -1.0F, 1.0F).rotateYXZ(1.0821041F, 3.2375858F, 0.0F)
            .rotateYXZ((float) (-Math.PI / 8), (float) (Math.PI * 3.0 / 4.0), 0.0F));

    /** Halfway between the two lights (full light), and at right angles to both (ambient light only). */
    private final Vector3f bright, side;
    /** The cosine between {@link #bright} and either light. */
    private final float cos;

    private SlotLight(Vector3f bright, Vector3f side, float cos) {
        this.bright = bright;
        this.side = side;
        this.cos = cos;
    }

    private static SlotLight turned(Matrix4f m) {
        return of(m.transformDirection(new Vector3f(LEVEL0)), m.transformDirection(new Vector3f(LEVEL1)));
    }

    /** Null when no direction is fully lit by the two lights together. */
    static SlotLight of(Vector3f light0, Vector3f light1) {
        Vector3f sum = new Vector3f(light0).add(light1);
        if (sum.lengthSquared() < 1.0E-6F) return null;
        sum.normalize();
        float cos = sum.dot(light0);
        if (AMBIENT + 2 * DIFFUSE * cos < 1.0F) return null;
        Vector3f side = new Vector3f(light0).cross(light1);
        if (side.lengthSquared() < 1.0E-6F) side = new Vector3f(sum).orthogonalize(sum);
        return new SlotLight(sum, side.normalize(), cos);
    }

    /** The brightness 1.7.10 to 1.14.4 gave a surface in a slot, for its normal in the slot's space (y down, z to the viewer). */
    static float legacyBrightness(float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (!(len > 1.0E-6F)) return 1.0F;
        return brightness(OLD0, OLD1, x / len, y / len, z / len);
    }

    static float brightness(Vector3f light0, Vector3f light1, float x, float y, float z) {
        return Math.min(1.0F, AMBIENT + DIFFUSE * (Math.max(0.0F, light0.dot(x, y, z)) + Math.max(0.0F, light1.dot(x, y, z))));
    }

    /** Sets the normal that takes this brightness (0.4 to 1). */
    void put(VertexConsumer vertex, float brightness) {
        float c = brightness >= 0.999F ? 1.0F : Math.max(0.0F, Math.min(1.0F, (brightness - AMBIENT) / (2 * DIFFUSE * cos)));
        float s = (float) Math.sqrt(1.0F - c * c);
        vertex.normal(bright.x * c + side.x * s, bright.y * c + side.y * s, bright.z * c + side.z * s);
    }

    /** A surface drawn with GL lighting off. */
    void unlit(VertexConsumer vertex) {
        put(vertex, 1.0F);
    }

    /** A surface drawn with GL lighting on, by its normal in the slot's space. */
    void lit(VertexConsumer vertex, float x, float y, float z) {
        put(vertex, legacyBrightness(x, y, z));
    }

    // ------------------------------------------------------------------ the item being drawn

    /** What {@link #enter} replaced. */
    public record Scope(SlotLight slot, SlotLight model, boolean modelLit) {}

    /** The lights of the slot item being drawn, and set while its baked model's quads need the old light (render thread). */
    private static SlotLight slot, model;
    private static boolean modelLit;

    /** An item model starts drawing in a slot; {@link #exit} ends it. */
    public static Scope enter(ItemStack stack, BakedModel baked) {
        Scope before = new Scope(slot, model, modelLit);
        boolean block = baked.usesBlockLight();
        // chosen by the model like the game does, not read from the shader: a mod that batches items sets the lights later
        slot = block ? BLOCK : FLAT;
        model = null;
        if (!baked.isCustomRenderer() && drawnByOldLight(stack.getItem())) {
            if (block) {
                if (!usualBlockAngle(baked)) model = slot;
                modelLit = true;
            } else if (baked instanceof dev.modding.legacyconnector.v1_12_2.client.Models1122.ModernView) {
                model = slot; // a mod's own model that is not gui3d: 1.12.2 drew it with lighting off, sides too
                modelLit = false;
            }
        }
        return before;
    }

    public static void exit(Scope before) {
        slot = before.slot;
        model = before.model;
        modelLit = before.modelLit;
    }

    /** The buffer a baked model's quads go to. */
    public static VertexConsumer quads(VertexConsumer buffer) {
        return model == null || !RenderSystem.isOnRenderThread() ? buffer : new SlotNormalConsumer(buffer, model, modelLit);
    }

    /** The lights of the slot being drawn; read from the shader when the item did not come through the game's item renderer. */
    static SlotLight current() {
        if (slot != null) return slot;
        Vector3f[] lights = RenderSystem.shaderLightDirections;
        return lights == null || lights.length < 2 || lights[0] == null || lights[1] == null ? null : of(lights[0], lights[1]);
    }

    /** block/block's slot angle, where old and new lights give a block's three visible sides nearly the same (no need to touch its quads). */
    private static boolean usualBlockAngle(BakedModel baked) {
        Vector3f r = baked.getTransforms().getTransform(ItemDisplayContext.GUI).rotation;
        return usualBlockAngle(r.x, r.y, r.z);
    }

    static boolean usualBlockAngle(float x, float y, float z) {
        return x == 30.0F && z == 0.0F && Math.abs(y) % 90.0F == 45.0F;
    }

    private static final java.util.Map<Item, Boolean> OLD_LIGHT = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether the item's mod is for a version with the old slot lights (all hosted ones up to 1.14.4). */
    private static boolean drawnByOldLight(Item item) {
        return OLD_LIGHT.computeIfAbsent(item, i -> {
            String mod = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getNamespace();
            LegacyVersion v = InPlaceMods.versionOfNamespace(mod).orElse(null);
            return v != null;
        });
    }
}

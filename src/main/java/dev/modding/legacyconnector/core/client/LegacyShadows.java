package dev.modding.legacyconnector.core.client;

import net.minecraft.client.renderer.entity.EntityRenderer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Legacy render event handlers resize or hide an entity's shadow by writing {@code Render.shadowSize} of the event's renderer
 * (LucraftCore's size changing from RenderLivingEvent.Pre, Morph from RenderPlayerEvent.Pre). The game draws the shadow from the
 * modern renderer's radius, right after the entity's model, so that radius is scaled by the factor the handlers applied.
 */
public final class LegacyShadows {
    /** The shadow size each legacy renderer had before any handler saw it. */
    private static final Map<Object, Float> BASE = new WeakHashMap<>();
    /** The own shadow radius of each modern renderer whose radius a handler's size has replaced. */
    private static final Map<Object, Float> OWN = new WeakHashMap<>();

    private LegacyShadows() {}

    /** Call with the legacy renderer's size before an event carrying it is posted. */
    public static void remember(Object legacyRenderer, float size) {
        BASE.putIfAbsent(legacyRenderer, size);
    }

    /**
     * Call with the size after the handlers ran. The renderer is an Object here: callers are common classes, and passing a PlayerRenderer as an
     * EntityRenderer makes the verifier load both on a dedicated server, which then does not start.
     */
    public static void forward(Object modernRenderer, Object legacyRenderer, float now) {
        if (!(modernRenderer instanceof EntityRenderer<?> modern)) return;
        Float base = BASE.get(legacyRenderer);
        if (base == null || (now == base && !OWN.containsKey(modern))) return;
        try {
            var field = EntityRenderer.class.getDeclaredField("shadowRadius");
            field.setAccessible(true);
            Float own = OWN.get(modern);
            if (own == null) OWN.put(modern, own = field.getFloat(modern));
            field.setFloat(modern, radius(own, base, now));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The modern radius for a legacy size: scaled by the handlers' factor, or the size itself when the legacy renderer had no shadow of its own. */
    static float radius(float own, float base, float now) {
        if (now == base) return own;
        return Math.max(0.0F, base > 0.0F ? own * now / base : now);
    }
}

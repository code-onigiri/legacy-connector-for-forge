package dev.modding.legacyconnector.core;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityEvent;

/**
 * Applies legacy entity size and eye-height writes ({@code Entity.setSize}, {@code entity.width}, {@code entity.height},
 * {@code player.eyeHeight}) on non-host (vanilla/modern) entities, the player included, through NeoForge's native {@link EntityEvent.Size}: a
 * per-entity override that {@link Entity#refreshDimensions()} answers, so the bounding box and eye height follow.
 * <p>
 * Legacy mods mutate those fields directly on players and mobs every tick (1.12.2 resizing mods: LucraftCore / PymTech; 1.7.10 movement
 * mods that crawl); without routing them into {@link Entity#refreshDimensions()}, 1.21.1 keeps the entity's default {@link EntityDimensions}
 * and overwrites any bounding-box edit on the next position update. The override holds while a legacy write is active and is cleared when the
 * legacy code writes the type's default size back.
 * <p>
 * {@code absolute}: the legacy size is the entity's size in every pose (1.7.10: a player's height did not change when sneaking, so a mod's
 * height wins over the modern crouching or swimming pose); otherwise a pose other than standing scales the pose's size by the override
 * (1.12.2, whose player shrank when sneaking like the modern one).
 */
public final class LegacyEntitySizes {
    private static final float EPS = 1e-4f;
    private static final float RESET_EPS = 1e-3f;
    private static final AtomicBoolean INSTALLED = new AtomicBoolean();
    private static final Map<Entity, Override> OVERRIDES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Boolean> REFRESHING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final class Override {
        float width;
        float height;
        float eyeHeight;
        boolean absolute;
    }

    private LegacyEntitySizes() {}

    private static void ensureInstalled() {
        if (INSTALLED.compareAndSet(false, true)) {
            MinecraftForge.EVENT_BUS.addListener(LegacyEntitySizes::onEntitySize);
        }
    }

    public static void setSize(Entity entity, float width, float height) {
        setSize(entity, width, height, false);
    }

    public static void setSize(Entity entity, float width, float height, boolean absolute) {
        if (entity == null || width <= 0.0f || height <= 0.0f) return;
        ensureInstalled();
        boolean had = hasOverride(entity);
        Override ov = getOrCreate(entity);
        ov.absolute = absolute;
        ov.width = width;
        ov.height = height;
        applyOrClear(entity, ov, had);
    }

    public static void setWidth(Entity entity, float width) {
        setWidth(entity, width, false);
    }

    public static void setWidth(Entity entity, float width, boolean absolute) {
        if (entity == null || width <= 0.0f) return;
        ensureInstalled();
        boolean had = hasOverride(entity);
        Override ov = getOrCreate(entity);
        ov.absolute = absolute;
        ov.width = width;
        applyOrClear(entity, ov, had);
    }

    public static void setHeight(Entity entity, float height) {
        setHeight(entity, height, false);
    }

    public static void setHeight(Entity entity, float height, boolean absolute) {
        if (entity == null || height <= 0.0f) return;
        ensureInstalled();
        boolean had = hasOverride(entity);
        Override ov = getOrCreate(entity);
        ov.absolute = absolute;
        ov.height = height;
        applyOrClear(entity, ov, had);
    }

    public static void setEyeHeight(Entity entity, float eyeHeight) {
        setEyeHeight(entity, eyeHeight, false);
    }

    public static void setEyeHeight(Entity entity, float eyeHeight, boolean absolute) {
        if (entity == null || eyeHeight <= 0.0f) return;
        ensureInstalled();
        boolean had = hasOverride(entity);
        Override ov = getOrCreate(entity);
        ov.absolute = absolute;
        ov.eyeHeight = eyeHeight;
        applyOrClear(entity, ov, had);
    }

    /** The eye height a legacy write set on this entity, or NaN when none did. */
    public static float storedEyeHeight(Entity entity) {
        synchronized (OVERRIDES) {
            Override ov = OVERRIDES.get(entity);
            return ov != null && ov.eyeHeight > 0.0f ? ov.eyeHeight : Float.NaN;
        }
    }

    /** The height a legacy write set on this entity, or NaN when none holds. */
    public static float storedHeight(Entity entity) {
        synchronized (OVERRIDES) {
            Override ov = OVERRIDES.get(entity);
            return ov != null && ov.height > 0.0f ? ov.height : Float.NaN;
        }
    }

    /** The width a legacy write set on this entity, or NaN when none holds. */
    public static float storedWidth(Entity entity) {
        synchronized (OVERRIDES) {
            Override ov = OVERRIDES.get(entity);
            return ov != null && ov.width > 0.0f ? ov.width : Float.NaN;
        }
    }

    private static boolean hasOverride(Entity entity) {
        synchronized (OVERRIDES) {
            return OVERRIDES.containsKey(entity);
        }
    }

    private static Override getOrCreate(Entity entity) {
        synchronized (OVERRIDES) {
            return OVERRIDES.computeIfAbsent(entity, k -> new Override());
        }
    }

    private static void applyOrClear(Entity entity, Override ov, boolean had) {
        EntityDimensions base = entity.getType().getDimensions();
        float w = ov.width > 0.0f ? ov.width : base.width;
        float h = ov.height > 0.0f ? ov.height : base.height;
        if (Math.abs(w - base.width) < RESET_EPS && Math.abs(h - base.height) < RESET_EPS && ov.eyeHeight <= 0.0f) {
            synchronized (OVERRIDES) {
                OVERRIDES.remove(entity);
            }
            if (had) refresh(entity);
            return;
        }
        if (Math.abs(entity.getBbWidth() - w) > EPS || Math.abs(entity.getBbHeight() - h) > EPS
                || (ov.eyeHeight > 0.0f && Math.abs(entity.getEyeHeight() - ov.eyeHeight) > EPS)) refresh(entity);
    }

    private static void refresh(Entity entity) {
        if (Boolean.TRUE.equals(REFRESHING.get())) return;
        REFRESHING.set(Boolean.TRUE);
        try {
            entity.refreshDimensions();
        } finally {
            REFRESHING.set(Boolean.FALSE);
        }
    }

    static void onEntitySize(EntityEvent.Size event) {
        Override ov;
        synchronized (OVERRIDES) {
            ov = OVERRIDES.get(event.getEntity());
        }
        if (ov == null) return;
        EntityDimensions current = event.getNewSize();
        EntityDimensions base = event.getEntity().getType().getDimensions();
        float width = ov.width > 0.0f ? ov.width : current.width;
        float height = ov.height > 0.0f ? ov.height : current.height;
        if (!ov.absolute && event.getPose() != net.minecraft.world.entity.Pose.STANDING) {
            width = current.width * (ov.width > 0.0f ? ov.width / base.width : 1.0f);
            height = current.height * (ov.height > 0.0f ? ov.height / base.height : 1.0f);
        }
        event.setNewSize(EntityDimensions.scalable(width, height));
        if (ov.eyeHeight > 0.0f) event.setNewEyeHeight(ov.eyeHeight);
    }

    /**
     * The dimensions an entity with a legacy override has: {@code width}, {@code height}, {@code eyeHeight} (0 = not set), {@code current}: what the
     * game gives for the pose, {@code base}: the type's standing size.
     */
    static EntityDimensions answer(float width, float height, float eyeHeight, boolean absolute, EntityDimensions current, EntityDimensions base,
            boolean standing) {
        float w = width > 0.0f ? width : current.width;
        float h = height > 0.0f ? height : current.height;
        if (!absolute && !standing && base.width > EPS && base.height > EPS) {
            w = current.width * (width > 0.0f ? width / base.width : 1.0f);
            h = current.height * (height > 0.0f ? height / base.height : 1.0f);
        }
        return EntityDimensions.scalable(w, h);
    }
}

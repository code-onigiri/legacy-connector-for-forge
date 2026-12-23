package dev.modding.legacyconnector.v1_7_10.entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

/**
 * 1.7.10 {@code Entity.setSize(width, height)}, {@code width}/{@code height} and player {@code eyeHeight} writes on a modern entity (the player,
 * vanilla mobs). Without Pehkui they become a per-entity size override that the modern dimensions answer ({@link LegacyEntitySizes}, absolute:
 * a 1.7.10 player kept its size when sneaking); with Pehkui installed they go through its hitbox and eye scales as before (the class that links
 * Pehkui's API is loaded only then).
 */
public final class EntitySizes1710 {
    private static final String PEHKUI_HELPER = "dev.modding.legacyconnector.v1_7_10.entity.PehkuiEntitySizes1710";
    private static final System.Logger LOGGER = System.getLogger("LegacyConnector/Test");
    private static volatile MethodHandle setSize;
    private static volatile MethodHandle setEyeHeight;
    private static volatile boolean attempted;
    private static volatile boolean warned;

    private EntitySizes1710() {}

    /** Changes the hitbox (and the eye with it). */
    public static void setSize(Entity entity, float width, float height) {
        if (!pehkui()) {
            dev.modding.legacyconnector.core.LegacyEntitySizes.setSize(entity, width, height, true);
            return;
        }
        MethodHandle target = helper("setSize");
        if (target == null) return;
        try {
            invokeSetSize(target, entity, width, height);
        } catch (Throwable error) {
            rethrowFatal(error);
            warn("Pehkui rejected a legacy Entity.setSize request; entity sizing for this request was skipped.", error);
        }
    }

    /** A legacy write of {@code width} alone. */
    public static void setWidth(Entity entity, float width) {
        if (!pehkui()) dev.modding.legacyconnector.core.LegacyEntitySizes.setWidth(entity, width, true);
        else setSize(entity, width, entity.getBbHeight());
    }

    /** A legacy write of {@code height} alone. */
    public static void setHeight(Entity entity, float height) {
        if (!pehkui()) dev.modding.legacyconnector.core.LegacyEntitySizes.setHeight(entity, height, true);
        else setSize(entity, entity.getBbWidth(), height);
    }

    /** Changes a player's camera height (above the feet). */
    public static void setEyeHeight(Entity entity, float eye) {
        if (!pehkui()) {
            dev.modding.legacyconnector.core.LegacyEntitySizes.setEyeHeight(entity, eye, true);
            return;
        }
        MethodHandle target = helper("setEyeHeight");
        if (target == null) return;
        try {
            invokeSetEyeHeight(target, entity, eye);
        } catch (Throwable error) {
            rethrowFatal(error);
            warn("Pehkui rejected a legacy eye-height request; entity sizing for this request was skipped.", error);
        }
    }

    /** Whether {@link #setEyeHeight} reaches the modern player (the size bridge is linked), so its eye height already holds a legacy change. */
    public static boolean appliesEyeHeight() {
        if (!pehkui()) return true;
        if (attempted) return setEyeHeight != null;
        return helper("setEyeHeight") != null;
    }

    private static boolean pehkui() {
        return dev.modding.legacyconnector.core.NativeMods.isLoaded("pehkui");
    }

    private static MethodHandle helper(String method) {
        if (!attempted) {
            synchronized (EntitySizes1710.class) {
                if (!attempted) {
                    try {
                        Class<?> helper = Class.forName(PEHKUI_HELPER, true, EntitySizes1710.class.getClassLoader());
                        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                        MethodHandle size = lookup.findStatic(helper, "setSize",
                                MethodType.methodType(void.class, Entity.class, float.class, float.class));
                        MethodHandle eye = lookup.findStatic(helper, "setEyeHeight",
                                MethodType.methodType(void.class, Entity.class, float.class));
                        setSize = size;
                        setEyeHeight = eye;
                    } catch (ReflectiveOperationException | LinkageError error) {
                        warn("Pehkui is installed but the Legacy Connector size bridge could not link its API.", error);
                    } finally {
                        attempted = true;
                    }
                }
            }
        }
        MethodHandle target = "setSize".equals(method) ? setSize : setEyeHeight;
        if (target == null) warn("Pehkui's legacy size bridge is unavailable; entity sizing for this request was skipped.", null);
        return target;
    }

    static void invokeSetSize(MethodHandle handle, Entity entity, float width, float height) throws Throwable {
        handle.invokeExact(entity, width, height);
    }

    static void invokeSetEyeHeight(MethodHandle handle, Entity entity, float eye) throws Throwable {
        handle.invokeExact(entity, eye);
    }

    private static void rethrowFatal(Throwable error) {
        if (error instanceof VirtualMachineError fatal) throw fatal;
        if (error instanceof ThreadDeath fatal) throw fatal;
    }

    private static void warn(String message, Throwable error) {
        if (warned) return;
        synchronized (EntitySizes1710.class) {
            if (warned) return;
            warned = true;
            if (error == null) LOGGER.log(System.Logger.Level.WARNING, message);
            else LOGGER.log(System.Logger.Level.WARNING, message, error);
        }
    }
}

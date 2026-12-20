package dev.modding.legacyconnector.compat.endercore;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.v1_12_2.bridge.ElytraProviders1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * EnderCore 1.12.2 (labelled compat, keyed by its API interface {@code com.enderio.core.common.interfaces.IElytraFlyingProvider}): its
 * coremod made {@code EntityPlayer.isElytraFlying()} ask a chest item implementing that interface (Ender IO's dark steel chestplate with
 * the elytra upgrade). The interface is registered as an elytra provider, so the hosted item answers NeoForge's elytra hooks through it.
 */
public final class EnderCoreElytra1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EnderCoreElytra");
    private static final String API = "com.enderio.core.common.interfaces.IElytraFlyingProvider";
    /** The interface's isElytraFlying, per item class (empty: the class does not implement it). */
    private static final Map<Class<?>, Optional<Method>> METHODS = new ConcurrentHashMap<>();
    private static volatile boolean failed;

    private EnderCoreElytra1122() {}

    public static void register() {
        ElytraProviders1122.register(EnderCoreElytra1122::flying);
    }

    private static Boolean flying(Object item, Object stack, Object entity, boolean stopping) {
        if (item == null || entity == null) return null;
        Method m = METHODS.computeIfAbsent(item.getClass(), EnderCoreElytra1122::find).orElse(null);
        if (m == null) return null;
        try {
            return (Boolean) m.invoke(item, entity, stack, stopping);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOG.warn("An elytra-providing item ({}) failed to answer whether it glides", item.getClass().getName(), e);
            }
            return false;
        }
    }

    private static Optional<Method> find(Class<?> cls) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Class<?> i : c.getInterfaces()) {
                Optional<Method> found = inInterface(i);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }

    private static Optional<Method> inInterface(Class<?> i) {
        if (i.getName().equals(API)) {
            for (Method m : i.getMethods()) {
                if (m.getName().equals("isElytraFlying") && m.getParameterCount() == 3) return Optional.of(m);
            }
        }
        for (Class<?> parent : i.getInterfaces()) {
            Optional<Method> found = inInterface(parent);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }
}

package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Items worn on the chest that keep their wearer gliding like an elytra. 1.12.2 Forge had no hook for this: libraries patched
 * {@code EntityPlayer.isElytraFlying()} with a coremod and asked the chest item through an interface of their own. Those patches have no
 * vanilla class to land on here, so each such library interface is registered as a provider (from a {@code compat} package) and the
 * hosted item answers NeoForge's {@code canElytraFly} through them.
 */
public final class ElytraProviders1122 {
    private ElytraProviders1122() {}

    /** Answers for one library's interface; null when the item does not implement it. */
    @FunctionalInterface
    public interface Provider {
        Boolean flying(Object legacyItem, Object legacyStack, Object legacyEntity, boolean stopping);
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();

    public static void register(Provider provider) {
        PROVIDERS.add(provider);
    }

    public static boolean any() {
        return !PROVIDERS.isEmpty();
    }

    /** Whether a provider says the item keeps the entity gliding; null when no provider knows the item. */
    public static Boolean flying(Object legacyItem, Object legacyStack, Object legacyEntity, boolean stopping) {
        for (Provider p : PROVIDERS) {
            Boolean r = p.flying(legacyItem, legacyStack, legacyEntity, stopping);
            if (r != null) return r;
        }
        return null;
    }
}

package dev.modding.legacyconnector.v1_7_10.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/**
 * Called right before a legacy item stack is drawn ({@code IItemRenderer}) or its tooltip is built ({@code addInformation}). Per-mod compat
 * registers here (from {@code compat}) when a mod's own drawing keeps state between stacks that 1.7.10 play never exposed, so the core
 * names no mod.
 */
public final class ItemDrawHooks {
    private ItemDrawHooks() {}

    private static final List<Consumer<ItemStack>> HOOKS = new CopyOnWriteArrayList<>();
    private static final java.util.Set<Class<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void register(Consumer<ItemStack> hook) {
        HOOKS.add(hook);
    }

    public static void before(ItemStack stack) {
        if (HOOKS.isEmpty() || stack == null) return;
        for (Consumer<ItemStack> hook : HOOKS) {
            try {
                hook.accept(stack);
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(hook.getClass())) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("Item draw hook {} failed: {}", hook.getClass().getName(), e.toString());
                }
            }
        }
    }
}

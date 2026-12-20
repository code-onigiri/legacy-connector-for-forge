package dev.modding.legacyconnector.v1_7_10.client;

import net.minecraft.world.entity.LivingEntity;

/** The living entity whose held item is being drawn on the render thread (set by ItemRendererHolderMixin1710), or null. */
public final class HeldItemHolder {
    private static LivingEntity current;

    private HeldItemHolder() {}

    public static LivingEntity enter(LivingEntity entity) {
        LivingEntity previous = current;
        current = entity;
        return previous;
    }

    public static void exit(LivingEntity previous) {
        current = previous;
    }

    public static LivingEntity current() {
        return current;
    }
}

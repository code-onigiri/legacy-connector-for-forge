package dev.modding.legacyconnector.core;

import net.minecraft.world.entity.LivingEntity;

/**
 * The legacy {@code setAbsorptionAmount}. On Minecraft 1.20.1 there is no MAX_ABSORPTION attribute cap.
 */
public final class LegacyAbsorption {
    private LegacyAbsorption() {}

    public static void set(LivingEntity living, float amount) {
        living.setAbsorptionAmount(Math.max(0, amount));
    }
}

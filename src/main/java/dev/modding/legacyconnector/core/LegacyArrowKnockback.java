package dev.modding.legacyconnector.core;

import net.minecraft.world.entity.projectile.AbstractArrow;

/** Forge 1.20.1 still stores Punch on the projectile itself. */
public final class LegacyArrowKnockback {
    private LegacyArrowKnockback() {}

    public static void set(AbstractArrow arrow, int strength) {
        arrow.setKnockback(strength);
    }

    public static int get(AbstractArrow arrow) {
        return arrow.getKnockback();
    }
}

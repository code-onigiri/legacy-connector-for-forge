package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.network.chat.Component;

/**
 * The old game's combat for legacy weapons ({@code combat.legacyAttacks}): no attack cooldown. The pure parts, kept apart from
 * {@link ItemBridge} so they can be tested without the shim.
 */
public final class LegacyCombat1710 {
    private LegacyCombat1710() {}

    /** Attacks per second that make the recharge instant (the attribute's maximum): the old game's "no cooldown". */
    public static final double NO_COOLDOWN_SPEED = 1024.0D;

    /** How a legacy weapon swings. */
    public enum Mode { MODERN_TABLE, NO_COOLDOWN, BARE_HAND }

    /** {@code items.modernCombat} wins over {@code combat.legacyAttacks}; with neither the weapon keeps the bare hand's speed. */
    public static Mode mode(boolean modernCombat, boolean legacyAttacks) {
        if (modernCombat) return Mode.MODERN_TABLE;
        return legacyAttacks ? Mode.NO_COOLDOWN : Mode.BARE_HAND;
    }

    /** Whether a tooltip line is the "Attack Speed" attribute line (a translatable whose arguments name the attack speed attribute). */
    public static boolean isAttackSpeedLine(Component line) {
        if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t) {
            for (Object arg : t.getArgs()) {
                if (arg instanceof Component c && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents n
                        && isAttackSpeedKey(n.getKey())) return true;
            }
        }
        return false;
    }

    /** The translation key of the attack speed attribute's name. */
    public static boolean isAttackSpeedKey(String key) {
        return "attribute.name.generic.attack_speed".equals(key);
    }
}

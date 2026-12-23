package dev.modding.legacyconnector.core;

import java.util.function.IntUnaryOperator;

/**
 * State of the calls the engine makes to legacy mods' enchantments after a hit and for armour protection, shared by all versions. The engine goes
 * through each version's own {@code EnchantmentHelper}, so that mods' mixins on it take part; the helper must know that call from a mod's own.
 */
public final class EnchantmentCalls {
    private static final ThreadLocal<Object> SUBJECT = new ThreadLocal<>();
    private static final ThreadLocal<Object> SWEPT = new ThreadLocal<>();

    private EnchantmentCalls() {}

    /** Runs a call to a legacy helper method about {@code subject} (its first argument) as the engine's: vanilla's enchantments are 1.21.1's business. */
    public static void run(Object subject, Runnable call) {
        Object before = SUBJECT.get();
        SUBJECT.set(subject);
        try {
            call.run();
        } finally {
            if (before == null) SUBJECT.remove();
            else SUBJECT.set(before);
        }
    }

    /** Asked once by the helper method: whether this is the engine's call about {@code subject}. What a mod calls from inside it is the mod's own call again. */
    public static boolean take(Object subject) {
        if (subject == null || SUBJECT.get() != subject) return false;
        SUBJECT.remove();
        return true;
    }

    /** Runs 1.21.1's after-hit effects for an entity a sweep only grazed: the old versions called no enchantment for it. */
    public static void swept(Object entity, Runnable call) {
        SWEPT.set(entity);
        try {
            call.run();
        } finally {
            SWEPT.remove();
        }
    }

    /** Whether these are the after-hit effects of a swept entity; asked once per hit. */
    public static boolean takeSwept(Object entity) {
        if (entity == null || SWEPT.get() != entity) return false;
        SWEPT.remove();
        return true;
    }

    /** Up to 1.8.9 the protection points were capped at 25 and then rolled, between half of them and all; 1.9 dropped the roll. */
    public static int roll(int points, IntUnaryOperator nextInt) {
        points = Math.max(0, Math.min(25, points));
        return (points + 1 >> 1) + nextInt.applyAsInt((points >> 1) + 1);
    }
}

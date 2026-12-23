package dev.modding.legacyconnector.util;

import java.lang.invoke.MethodType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Which side moves a living entity. Up to 1.19.2 {@code LivingEntity.travel} ran when {@code isEffectiveAi() || isControlledByLocalInstance()}: the server
 * always moved the entity, and a client did too while its player steered it. Since 1.19.4 only {@code isControlledByLocalInstance()} is asked, whose own
 * answer includes the server. An older mod's override of it answers just "a player steers this" (false on the server), and its entity then never moved
 * by its motion again. For such a class the old condition is kept; every other entity keeps the game's.
 */
public final class TravelSide {
    /** A modern entity standing for a legacy one, which knows whether the legacy class answers the question itself. */
    public interface Hosted {
        boolean legacyconnector$ownSteering();
    }

    private static final ClassValue<Boolean> OWN_STEERING = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            OwnMethods.Found own = OwnMethods.find(type, "isControlledByLocalInstance", MethodType.methodType(boolean.class));
            return own != null && serverAlwaysMoved(LegacyCallers.sourceVersion(own.declaredBy()));
        }
    };

    private TravelSide() {}

    /** The condition of {@code travel}: {@code steeredHere} is what {@code isControlledByLocalInstance()} answered. */
    public static boolean moves(LivingEntity self, boolean steeredHere) {
        if (steeredHere || !self.isEffectiveAi()) return steeredHere;
        return self instanceof Hosted h ? h.legacyconnector$ownSteering() : OWN_STEERING.get(self.getClass());
    }

    /** The in-place hosted versions with the old condition: 1.13 to 1.19.3 (the empty string is a 1.20.1 jar or no translated one). */
    static boolean serverAlwaysMoved(String sourceVersion) {
        String[] v = sourceVersion.split("[^0-9]+");
        if (v.length < 2 || !v[0].equals("1") || v[1].isEmpty()) return false;
        int minor = Integer.parseInt(v[1]);
        int patch = v.length > 2 && !v[2].isEmpty() ? Integer.parseInt(v[2]) : 0;
        return minor >= 13 && (minor < 19 || minor == 19 && patch < 4);
    }
}

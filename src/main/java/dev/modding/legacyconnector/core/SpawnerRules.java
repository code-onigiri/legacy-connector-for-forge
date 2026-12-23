package dev.modding.legacyconnector.core;

import java.util.function.Predicate;
import net.minecraft.world.entity.EntityType;

/**
 * Which spawner pre-checks apply to an entity type. 1.21.1's {@code BaseSpawner.serverTick} rejects a candidate position before the mob exists
 * when the type's box collides ({@code noCollision}) or its registered spawn placement says no; the spawners of 1.4.7 to 1.12.2 made the mob,
 * put it at the candidate position and asked only the mob's own rule ({@code getCanSpawnHere}, which a mod's mob may override to allow a spot
 * inside blocks: OreSpawn's worms next to their buried spawners). For a hosted legacy entity type the layer's mob host asks that rule after the
 * creation ({@code checkSpawnRules}), so the pre-checks are skipped; vanilla and modern mods' types keep the game's rules.
 */
public final class SpawnerRules {
    private SpawnerRules() {}

    /** Replaceable in tests. */
    static Predicate<EntityType<?>> hosted = SpawnerRules::hostedLegacy;

    private static boolean hostedLegacy(EntityType<?> type) {
        try {
            if (dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts.info(type) != null) return true;
        } catch (LinkageError | RuntimeException ignored) {
            // the 1.7.10 host is not usable: not hosted by it
        }
        try {
            return dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.info(type) != null;
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }

    /** Whether the game's pre-creation checks (box collision, spawn placement predicate) apply to a spawner spawning this type. */
    public static boolean preChecksApply(EntityType<?> type) {
        return type == null || !hosted.test(type);
    }
}

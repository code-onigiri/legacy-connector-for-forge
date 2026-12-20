package dev.modding.legacyconnector.api;

import java.util.function.Function;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import dev.modding.legacyconnector.api.internal.Hosting;

/**
 * Entity conversion between modern entities and the legacy views legacy mods see (API 0.5). A legacy entity is an opaque {@code Object}:
 * an instance of the legacy version's {@code net.minecraft.entity.Entity}; use it with {@link LegacyAccess}.
 */
public final class LegacyEntities {
    private LegacyEntities() {}

    /**
     * The legacy view of {@code modern}, made when there is none yet: the same object for the same entity while it lives, so legacy code
     * keying by entity identity keeps working. {@code null} for {@code null}. Forge 1.20.1 mods use modern entities: {@code modern} itself.
     */
    public static Object toLegacy(Entity modern, LegacyVersion version) {
        return Hosting.entityToLegacy(modern, version, true);
    }

    /** The legacy view of {@code modern} if one exists already, else {@code null} (nothing is created: cheap in per-tick code). */
    public static Object existing(Entity modern, LegacyVersion version) {
        return Hosting.entityToLegacy(modern, version, false);
    }

    /** The modern entity behind a legacy one, or {@code null} (not a legacy entity, or one not in a world yet). */
    public static Entity fromLegacy(Object legacyEntity) {
        return Hosting.entityFromLegacy(legacyEntity);
    }

    /**
     * A legacy AI task ({@code EntityAIBase} of 1.7.10 and older, or of 1.12.2) that runs a modern goal, as the layer's own vanilla tasks
     * do: add it to the legacy living's {@code tasks} with {@code addTask}. {@code goal} is called once, on the task's first use, with the
     * living's modern mob; when that mob is not a {@code PathfinderMob}, or {@code goal} returns null or throws, the task never runs.
     * {@code mutexBits} are the legacy task's (1 move, 2 look, 4 swim...). Throws {@code IllegalArgumentException} for an object that is
     * not a legacy {@code EntityLiving} of a version with task lists (Beta 1.7.3 and Forge 1.20.1 have none). API 0.5.
     */
    public static Object aiTask(Object legacyLiving, int mutexBits, Function<PathfinderMob, Goal> goal) {
        return Hosting.aiTask(legacyLiving, mutexBits, goal);
    }
}

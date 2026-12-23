package dev.modding.legacyconnector.core;

import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import org.slf4j.LoggerFactory;

/**
 * What 1.7.10 to 1.12.2 mods attached to a vanilla entity (extended properties, capabilities) and the layers keep in its persistent data: each layer
 * puts it there right before the entity is written, and reads it when the entity's stored data was read (see {@code EntityLegacyDataMixin}).
 */
public final class EntityLegacyData {
    private record Keeper(Consumer<Entity> save, Consumer<Entity> load) {}

    private static volatile Keeper[] keepers = {};

    private EntityLegacyData() {}

    public static synchronized void keep(Consumer<Entity> save, Consumer<Entity> load) {
        Keeper[] more = java.util.Arrays.copyOf(keepers, keepers.length + 1);
        more[keepers.length] = new Keeper(save, load);
        keepers = more;
    }

    public static void saving(Entity entity) {
        if (keepers.length == 0 || entity.level() == null || entity.level().isClientSide()) return;
        for (Keeper k : keepers) run(entity, k.save, "save");
    }

    public static void loaded(Entity entity) {
        for (Keeper k : keepers) run(entity, k.load, "load");
    }

    private static void run(Entity entity, Consumer<Entity> call, String what) {
        try {
            call.accept(entity);
        } catch (RuntimeException | LinkageError e) {
            // the entity itself must still be saved
            LoggerFactory.getLogger("LegacyConnector/Entities").warn("Legacy data of {} failed to {}", entity.getType(), what, e);
        }
    }
}

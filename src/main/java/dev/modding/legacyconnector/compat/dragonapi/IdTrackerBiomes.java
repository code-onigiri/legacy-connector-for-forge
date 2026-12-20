package dev.modding.legacyconnector.compat.dragonapi;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DragonAPI's ID collision tracker ({@code Reika.DragonAPI.Auxiliary.Trackers.IDCollisionTracker}) for moved biomes. Every Reika mod records
 * its biome ids there in preInit, from its config, before it builds the biomes (in init); in postInit {@code check()} compares each id's
 * slot with the recorded class and throws, which disables DragonAPI. When two mods are configured for the same biome id, the layer gives
 * the biome built second a free id ({@code BiomeGenBase.mcc$resolveIdConflict}); which one that is depends on the mod set. Right before
 * the check, each recorded biome id is moved to the id its biome really holds ({@link BiomeGenBase#mcc$idNow}), so the check sees what the
 * game has. Called from {@code DragonApiBiomeIdMixin}; reflective because the tracker's data is private.
 */
public final class IdTrackerBiomes {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/DragonAPI");

    private IdTrackerBiomes() {}

    public static void beforeCheck(Object tracker) {
        try {
            Field dataField = tracker.getClass().getDeclaredField("data");
            dataField.setAccessible(true);
            Map<?, ?> data = (Map<?, ?>) dataField.get(tracker);
            for (Map.Entry<?, ?> e : data.entrySet()) {
                if (!"BIOME".equals(String.valueOf(e.getKey()))) continue;
                remap(e.getValue());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            LOG.warn("Could not move DragonAPI's recorded biome ids to the biomes' real ids; its ID check sees the config values", ex);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void remap(Object idData) throws ReflectiveOperationException {
        Field classesField = idData.getClass().getDeclaredField("classes");
        Field idsField = idData.getClass().getDeclaredField("IDs");
        classesField.setAccessible(true);
        idsField.setAccessible(true);
        HashMap<Integer, Class> classes = (HashMap<Integer, Class>) classesField.get(idData);
        Object ids = idsField.get(idData); // MultiMap<DragonAPIMod, Integer>
        Map<Integer, Integer> moves = new HashMap<>();
        for (Map.Entry<Integer, Class> c : classes.entrySet()) {
            int now = BiomeGenBase.mcc$idNow(c.getKey(), c.getValue());
            if (now != c.getKey()) moves.put(c.getKey(), now);
        }
        if (moves.isEmpty()) return;
        Map<Integer, Class> moved = new HashMap<>();
        for (Map.Entry<Integer, Integer> m : moves.entrySet()) moved.put(m.getValue(), classes.remove(m.getKey()));
        classes.putAll(moved);
        Class<?> mm = ids.getClass();
        Method keySet = mm.getMethod("keySet");
        Method contains = mm.getMethod("containsValueForKey", Object.class, Object.class);
        Method remove = mm.getMethod("remove", Object.class, Object.class);
        Method add = mm.getMethod("addValue", Object.class, Object.class);
        for (Object mod : new ArrayList<>((java.util.Collection<?>) keySet.invoke(ids))) {
            List<Integer> mine = new ArrayList<>();
            for (Integer from : moves.keySet()) if ((Boolean) contains.invoke(ids, mod, from)) mine.add(from);
            for (Integer from : mine) {
                remove.invoke(ids, mod, from);
                add.invoke(ids, mod, moves.get(from));
            }
        }
        LOG.info("DragonAPI's ID check uses the biome ids the layer gave moved biomes (configured id to id now): {}", moves);
    }
}

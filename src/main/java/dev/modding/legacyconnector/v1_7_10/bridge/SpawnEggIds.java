package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityList;
import legacyconnector.v1_7_10.net.minecraft.tileentity.MobSpawnerBaseLogic;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;

/**
 * 1.7.10's spawn egg was one item, {@code spawn_egg}, whose damage is the entity's numeric id ({@code EntityList}): vanilla mobs'
 * (50 creeper, 90 pig, ...) and those mods registered with an egg. 1.21 has one egg item per entity type. Mods build eggs as
 * {@code new ItemStack(Items.spawn_egg, 1, id)} (mob capture weapons, loot, trades) and read the id back with {@code getItemDamage}:
 * both directions go through the entity's modern type here. The item data fixers cannot do this (1.12 kept the entity in NBT), so
 * every such stack used to become the same egg.
 */
public final class SpawnEggIds {
    private static final Map<EntityType<?>, Integer> LEGACY_ID = new ConcurrentHashMap<>();
    private static final Map<EntityType<?>, Integer> MISSED = new ConcurrentHashMap<>();

    private SpawnEggIds() {}

    /** The modern egg of legacy entity id {@code id}; null when that id has no entity or the entity no egg. */
    public static SpawnEggItem eggOf(int id) {
        EntityType<?> type = typeOf(id);
        return type == null ? null : SpawnEggItem.byId(type);
    }

    private static EntityType<?> typeOf(int id) {
        String name = EntityList.getStringFromID(id);
        if (name == null) return null;
        EntityType<?> type = MobSpawnerBaseLogic.typeFor(name);
        if (type != null) LEGACY_ID.putIfAbsent(type, id);
        return type;
    }

    /** The legacy entity id of a modern egg (the damage 1.7.10 gave it); -1 when its entity has no legacy id. */
    public static int legacyId(SpawnEggItem egg) {
        return legacyIdOf(egg.getType(null));
    }

    /** The legacy entity id of a modern entity type (vanilla mobs' 1.7.10 ids, mods' EntityList ids); -1 when it has none. */
    public static int legacyIdOf(EntityType<?> type) {
        if (type == null) return -1;
        Integer known = LEGACY_ID.get(type);
        if (known != null) return known;
        int size = EntityList.IDtoClassMapping.size();
        Integer missedAt = MISSED.get(type);
        if (missedAt != null && missedAt == size) return -1; // no id when the table last had this size (modern-only mobs)
        for (Integer id : EntityList.IDtoClassMapping.keySet().toArray(new Integer[0])) {
            if (typeOf(id) == type) return id;
        }
        MISSED.put(type, size);
        return -1;
    }
}

package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.event.level.LevelEvent;
import dev.modding.legacyconnector.core.degraded.LegacyCall;
import dev.modding.legacyconnector.v1_7_10.dimension.LegacyChunkGenerator;

/**
 * The spawn lists of a mod dimension's own chunk provider. 1.7.10's natural spawner asked {@code getPossibleCreatures} of the
 * dimension's generator for every creature type, the mod's own {@code EnumHelper.addCreatureType} ones included; the modern spawner only
 * reads the biome. Entries the biome does not already have are added to the position's potential spawns.
 */
public final class ProviderSpawns1710 {
    private ProviderSpawns1710() {}

    private record Key(EntityType<?> type, int weight, int min, int max) {}

    private static final Map<Key, MobSpawnSettings.SpawnerData> DATA = new ConcurrentHashMap<>();

    /**
     * The one {@code SpawnerData} of these values. The spawner picks an entry, then asks for the list again and checks that the chosen
     * one is in it: a new instance each time never is, and nothing spawns.
     */
    static MobSpawnSettings.SpawnerData data(EntityType<?> type, int weight, int min, int max) {
        int low = Math.max(1, min);
        return DATA.computeIfAbsent(new Key(type, weight, low, Math.max(low, max)),
                k -> new MobSpawnSettings.SpawnerData(k.type(), k.weight(), k.min(), k.max()));
    }

    public static void onPotentialSpawns(LevelEvent.PotentialSpawns e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        if (!(level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator generator) || !generator.mcc$worldType().isEmpty()) return;
        IChunkProvider provider = generator.mcc$provider();
        if (provider == null) return;
        MobCategory category = e.getMobCategory();
        var pos = e.getPos();
        // A mod's own provider answers for the dimension: its list replaces the biome's (null or empty = no mob of that type), as 1.7.10's
        // spawner asked only the provider. The biome's own list (modern monsters of the plains template...) would otherwise stay.
        String providerClass = provider.getClass().getName();
        boolean replace = !providerClass.startsWith("legacyconnector.") && !providerClass.startsWith("dev.modding.legacyconnector.");
        boolean cleared = false;
        for (EnumCreatureType type : EnumCreatureType.values()) {
            if (type.mcc$modern() != category) continue;
            try {
                List<?> list = provider.getPossibleCreatures(type, pos.getX(), pos.getY(), pos.getZ());
                if (replace && !cleared) {
                    cleared = true;
                    for (var old : List.copyOf(e.getSpawnerDataList())) e.removeSpawnerData(old);
                }
                if (list == null) continue;
                for (Object o : list) {
                    if (!(o instanceof BiomeGenBase.SpawnListEntry entry) || entry.itemWeight <= 0) continue;
                    EntityType<?> modern = SpawnClasses.modernType(entry.entityClass);
                    if (modern == null || modern.getCategory() == MobCategory.MISC || listed(e, modern)) continue;
                    e.addSpawnerData(data(modern, entry.itemWeight, entry.minGroupCount, entry.maxGroupCount));
                }
                registeredSpawns(e, level, list, type, pos.getX(), pos.getZ());
            } catch (RuntimeException | LinkageError failure) {
                LegacyCall.failed("getPossibleCreatures", provider, failure, null);
            }
        }
    }

    /**
     * FML's {@code EntityRegistry.addSpawn} put its entry into each named biome's own list; here it becomes a biome modifier and that list stays
     * as the biome made it. A provider that answers with its biome's list ({@code getBiomeGenForCoords(x, z).getSpawnableList(type)}: a mod's
     * own dimensions) therefore lacked every mob the mod added with addSpawn, and replacing the biome's list with it left
     * nothing to spawn (#644). When the answer is that biome's own list, the addSpawn entries of that biome and type join it, as in 1.7.10.
     */
    private static void registeredSpawns(LevelEvent.PotentialSpawns e, ServerLevel level, List<?> list, EnumCreatureType type, int x, int z) {
        BiomeGenBase biome;
        try {
            biome = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level).getBiomeGenForCoords(x, z);
            if (biome == null || biome.getSpawnableList(type) != list) return;
        } catch (RuntimeException | LinkageError failure) {
            return;
        }
        for (var s : legacyconnector.v1_7_10.cpw.mods.fml.common.registry.EntityRegistry.mcc$spawns()) {
            if (s.type() != type || s.weight() <= 0 || s.biomes().stream().noneMatch(b -> b == biome)) continue;
            EntityType<?> modern = SpawnClasses.modernType(s.entityClass());
            // a type has one modern category (as the biome modifiers place it): a mob the mod added as creature and monster joins its own list only
            if (modern == null || modern.getCategory() != e.getMobCategory() || listed(e, modern)) continue;
            e.addSpawnerData(data(modern, s.weight(), s.min(), s.max()));
        }
    }

    private static boolean listed(LevelEvent.PotentialSpawns e, EntityType<?> type) {
        for (var data : e.getSpawnerDataList()) if (data.type == type) return true;
        return false;
    }
}

package dev.modding.legacyconnector.core.registry;

import dev.modding.legacyconnector.core.NameMappings;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegistryManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads worlds saved with an id the layer has renamed since. 1.20.1's registries take no aliases from outside, but Forge asks about each id a
 * world holds and the game does not ({@link MissingMappingsEvent}); one remapped there keeps its number and stays an alias in that world's
 * saved registry, so stacks and blocks in chunks loaded much later resolve too.
 */
public final class RenamedIds {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Names");
    /** registry -> old id -> new id. */
    private static final Map<ResourceKey<?>, Map<ResourceLocation, ResourceLocation>> RENAMED = new ConcurrentHashMap<>();

    private RenamedIds() {}

    public static void register(IEventBus game) {
        game.addListener((MissingMappingsEvent e) -> remap(e, e.getKey()));
    }

    /** Content of that registry was known as {@code old}; the first answer for an old id stands. */
    public static void add(ResourceKey<?> registry, ResourceLocation old, ResourceLocation now) {
        if (!old.equals(now)) RENAMED.computeIfAbsent(registry, k -> new ConcurrentHashMap<>()).putIfAbsent(old, now);
    }

    @SuppressWarnings("unchecked")
    private static <T> void remap(MissingMappingsEvent event, ResourceKey<? extends Registry<?>> key) {
        ResourceKey<Registry<T>> registry = (ResourceKey<Registry<T>>) (ResourceKey<?>) key;
        IForgeRegistry<T> active = RegistryManager.ACTIVE.getRegistry(registry);
        if (active == null) return;
        Map<ResourceLocation, ResourceLocation> own = RENAMED.getOrDefault(key, Map.of());
        boolean named = key.equals(Registries.ITEM) || key.equals(Registries.BLOCK);
        Map<ResourceLocation, ResourceLocation> formers = named ? NameMappings.renamedSubtypes(NameMappings.Kind.BLOCK_ITEM) : Map.of();
        Map<ResourceLocation, ResourceLocation> mapped = named ? NameMappings.aliases(NameMappings.Kind.BLOCK_ITEM) : Map.of();
        int remapped = 0;
        for (MissingMappingsEvent.Mapping<T> m : event.getAllMappings(registry)) {
            ResourceLocation now = resolve(m.getKey(), id -> {
                ResourceLocation to = formers.get(id);
                if (to == null) to = own.get(id);
                return to != null ? to : mapped.get(id);
            }, active::containsKey);
            if (now == null) continue;
            m.remap(active.getValue(now));
            LOG.debug("{} {} of the world is {} now", key.location(), m.getKey(), now);
            remapped++;
        }
        if (remapped > 0) LOG.info("{} id(s) of {} in this world were renamed since it was saved; loaded under their new ids", remapped, key.location());
    }

    /** The registered id {@code old} leads to over one or more renames, or null. */
    static ResourceLocation resolve(ResourceLocation old, Function<ResourceLocation, ResourceLocation> renamed, Predicate<ResourceLocation> registered) {
        Set<ResourceLocation> seen = new HashSet<>();
        for (ResourceLocation id = renamed.apply(old); id != null && seen.add(id); id = renamed.apply(id)) if (registered.test(id)) return id;
        return null;
    }
}

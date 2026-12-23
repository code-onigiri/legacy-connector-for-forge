package dev.modding.legacyconnector.core.worldgen;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

/**
 * The colours mods answer through Forge's {@code BiomeEvent.GetGrassColor}, {@code GetFoliageColor} and {@code GetWaterColor} (1.6.4 to 1.12.2). The
 * event was posted for every colour the client looked up, carried the colour it would use and might be answered differently each time (a mod's
 * season), often by a handler only the client registers. So it is asked where the modern biome gives its colour, never evaluated once into a data
 * pack. A lane is only added when one of its mods listens; without one a colour lookup reads an empty array and changes nothing.
 */
public final class LegacyBiomeColors {
    public enum Kind { GRASS, FOLIAGE, WATER }

    /** What one version's listeners make of a colour. */
    public interface Lane {
        /** The colour of the biome after the listeners, or {@code color} itself when none changes it (or the biome is none of the version's). */
        int apply(Kind kind, ResourceLocation biome, int color);
    }

    /** A value and whether working it out reached the event. */
    public record Probe<T>(T value, boolean posts) {}

    private static final Lane[] NONE = {};
    private static final Lane[][] LANES = {NONE, NONE, NONE};
    private static volatile Lane[][] lanes = LANES.clone();
    private static final ThreadLocal<boolean[]> PROBE = new ThreadLocal<>();
    private static final java.util.concurrent.atomic.AtomicBoolean FAILED = new java.util.concurrent.atomic.AtomicBoolean();

    private LegacyBiomeColors() {}

    /** A mod of the lane listens for the kind of colour. */
    public static synchronized void add(Kind kind, Lane lane) {
        Lane[] old = lanes[kind.ordinal()];
        for (Lane l : old) if (l == lane) return;
        Lane[][] next = lanes.clone();
        next[kind.ordinal()] = java.util.Arrays.copyOf(old, old.length + 1);
        next[kind.ordinal()][old.length] = lane;
        lanes = next;
    }

    public static boolean listened(Kind kind) {
        return lanes[kind.ordinal()].length != 0;
    }

    /** The colour of a modern biome after the legacy listeners; {@code color} unchanged when there are none. */
    public static int color(Kind kind, Biome biome, int color) {
        if (!listened(kind) || !dev.modding.legacyconnector.core.LegacyConfig.biomeClimate()) return color;
        ResourceLocation id = Ids.of(biome);
        return id == null ? color : color(kind, id, color);
    }

    static int color(Kind kind, ResourceLocation biome, int color) {
        int out = color;
        for (Lane lane : lanes[kind.ordinal()]) {
            try {
                out = lane.apply(kind, biome, out);
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.compareAndSet(false, true)) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Biomes").warn("The {} colour of {} could not be asked of the legacy mods (logged once)", kind, biome, e);
                }
            }
        }
        return out;
    }

    /**
     * Works out a colour without posting its event: the shims' event methods ask {@link #probing} and answer the original colour. Tells the biomes
     * whose own colour method never reached the event (a fixed colour) from those it applied to, and keeps a listener's answer of the moment out of
     * the generated biomes.
     */
    public static <T> Probe<T> probe(Supplier<T> colour) {
        boolean[] outer = PROBE.get();
        boolean[] own = {false};
        PROBE.set(own);
        try {
            T value = colour.get();
            return new Probe<>(value, own[0]);
        } finally {
            if (outer == null) PROBE.remove();
            else PROBE.set(outer);
        }
    }

    /** Whether a {@link #probe} runs on this thread; it notes that the event would have been posted. */
    public static boolean probing() {
        boolean[] probe = PROBE.get();
        if (probe == null) return false;
        probe[0] = true;
        return true;
    }

    static synchronized void clear() {
        lanes = LANES.clone();
    }

    /** The registry names of the biome objects of the running server and of the client's world, which are different objects in one game. */
    private static final class Ids {
        private record Known(Registry<Biome> server, Registry<Biome> client, Map<Biome, ResourceLocation> ids) {}

        private static volatile Known known = new Known(null, null, Map.of());

        static ResourceLocation of(Biome biome) {
            ResourceLocation id = known.ids.get(biome);
            return id != null ? id : read(biome);
        }

        private static synchronized ResourceLocation read(Biome biome) {
            var running = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            Registry<Biome> server = running == null ? null : running.registryAccess().registry(Registries.BIOME).orElse(null);
            Registry<Biome> client = net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient() ? ClientSide.biomes() : null;
            Known now = known;
            if (server != now.server || client != now.client) {
                Map<Biome, ResourceLocation> ids = new IdentityHashMap<>();
                if (server != null) server.entrySet().forEach(e -> ids.put(e.getValue(), e.getKey().location()));
                if (client != null) client.entrySet().forEach(e -> ids.put(e.getValue(), e.getKey().location()));
                known = now = new Known(server, client, ids);
            }
            return now.ids.get(biome);
        }
    }

    private static final class ClientSide {
        static Registry<Biome> biomes() {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return level == null ? null : level.registryAccess().registry(Registries.BIOME).orElse(null);
        }
    }
}

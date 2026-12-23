package dev.modding.legacyconnector.core.worldgen;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Two kinds of Forge's {@code PopulateChunkEvent.Populate} stop the modern feature when a legacy mod denies them: {@code DUNGEON} (monster rooms) and
 * {@code ICE} (the top layer freeze). Mods answer per chunk (by season, by chance) and many build their own version in the handler before they deny,
 * so a kind goes out once per chunk: when the first feature of the kind is about to be placed, or, when no feature asked, with the other population
 * events ({@link #asked}). The answers belong to one chunk's decoration on the thread that runs it and are gone when it ends, however it ends.
 * While no legacy mod listens nothing is kept and nothing is asked. Switch: {@code worldgen.deniedKinds}. All other kinds only go out as events.
 */
public final class DeniedKinds {
    public enum Kind {
        DUNGEON, ICE
    }

    /** One hosted version's event. */
    public interface Source {
        /** Whether a legacy mod listens for the kinds. */
        boolean listens();

        /** Posts the kind for a chunk; whether a mod denied it. A failure is the caller's to handle. */
        boolean denies(WorldGenLevel level, int chunkX, int chunkZ, Kind kind);
    }

    /** The answers for the chunk a thread is decorating. */
    private static final class Answers {
        final WorldGenLevel level;
        final int chunkX, chunkZ;
        final Map<Source, Set<Kind>> asked = new java.util.IdentityHashMap<>();
        final Set<Kind> denied = EnumSet.noneOf(Kind.class);

        Answers(WorldGenLevel level, int chunkX, int chunkZ) {
            this.level = level;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        boolean of(WorldGenLevel other, int x, int z) {
            return x == chunkX && z == chunkZ && (other == level || other.getLevel() == level.getLevel());
        }
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();
    private static final ThreadLocal<Answers> CURRENT = new ThreadLocal<>();
    private static final Map<PlacedFeature, Optional<Kind>> KINDS = new ConcurrentHashMap<>();

    static {
        // keyed by the placed features of one world's data packs
        dev.modding.legacyconnector.core.WorldStateReset.onServerStopped(KINDS::clear);
    }

    private DeniedKinds() {}

    public static void addSource(Source source) {
        SOURCES.add(source);
    }

    static void removeSource(Source source) {
        SOURCES.remove(source);
    }

    private static boolean wanted() {
        for (Source s : SOURCES) if (s.listens()) return dev.modding.legacyconnector.core.LegacyConfig.deniedKinds();
        return false;
    }

    /** Runs a chunk's biome decoration; the answers given during it end with it. */
    public static void decorating(WorldGenLevel level, int chunkX, int chunkZ, Runnable decoration) {
        if (!wanted() || !asksIn(level)) {
            decoration.run();
            return;
        }
        Answers outer = CURRENT.get(); // a legacy generator may populate another chunk from within this one
        CURRENT.set(new Answers(level, chunkX, chunkZ));
        try {
            decoration.run();
        } finally {
            if (outer == null) CURRENT.remove(); else CURRENT.set(outer);
        }
    }

    /** The Nether's and the End's generators posted neither kind. */
    private static boolean asksIn(WorldGenLevel level) {
        Level full = level.getLevel();
        return full == null || full.dimension() != Level.NETHER && full.dimension() != Level.END;
    }

    /** Whether a placed feature may run: false when it is of one of the kinds and a legacy mod denied that kind for this chunk. */
    public static boolean allow(PlacedFeature feature, WorldGenLevel level, BlockPos origin) {
        if (!wanted()) return true;
        var kind = KINDS.computeIfAbsent(feature, f -> level.registryAccess().registry(Registries.PLACED_FEATURE)
                .flatMap(r -> r.getResourceKey(f)).flatMap(k -> Optional.ofNullable(kindOf(k.location()))));
        return kind.isEmpty() || allow(kind.get(), level, origin.getX() >> 4, origin.getZ() >> 4);
    }

    static Kind kindOf(ResourceLocation feature) {
        if (!feature.getNamespace().equals("minecraft")) return null;
        return switch (feature.getPath()) {
            case "monster_room", "monster_room_deep" -> Kind.DUNGEON;
            case "freeze_top_layer" -> Kind.ICE;
            default -> null;
        };
    }

    static boolean allow(Kind kind, WorldGenLevel level, int chunkX, int chunkZ) {
        Answers answers = CURRENT.get();
        if (answers == null || !answers.of(level, chunkX, chunkZ)) return true; // a feature placed outside a chunk's decoration
        for (Source s : SOURCES) {
            if (!s.listens() || !answers.asked.computeIfAbsent(s, k -> EnumSet.noneOf(Kind.class)).add(kind)) continue;
            try {
                if (s.denies(level, chunkX, chunkZ, kind)) answers.denied.add(kind);
            } catch (RuntimeException | LinkageError e) { // not denied
                GenerationFailures.report(org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldGen"), "populate event " + kind, null,
                        "chunk " + chunkX + "," + chunkZ, e);
            }
        }
        return !answers.denied.contains(kind);
    }

    /** Whether the source's kind already went out for the chunk this thread decorates: the population events leave it out then. */
    public static boolean asked(Source source, WorldGenLevel level, int chunkX, int chunkZ, Kind kind) {
        if (!wanted()) return false;
        Answers answers = CURRENT.get();
        if (answers == null || !answers.of(level, chunkX, chunkZ)) return false;
        Set<Kind> kinds = answers.asked.get(source);
        return kinds != null && kinds.contains(kind);
    }

    /** Whether this thread holds answers (tests). */
    static boolean holdsAnswers() {
        return CURRENT.get() != null;
    }
}

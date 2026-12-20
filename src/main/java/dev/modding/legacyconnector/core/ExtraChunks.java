package dev.modding.legacyconnector.core;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Loaded chunks a mod keeps outside the chunk map. Legacy lists of "every loaded chunk" ({@code ChunkProviderServer.getLoadedChunks},
 * the tile entities of the loaded chunks) are built by walking the chunk map, and a mod that stores chunks elsewhere (ship plots) hooks
 * only the single-chunk lookups ({@link ReadyChunks}), so those chunks are added from the sources registered here (in {@code compat}).
 */
public final class ExtraChunks {
    private ExtraChunks() {}

    /** Calls {@code out} for every fully loaded chunk of the level the source keeps. */
    public interface Source {
        void forEach(ServerLevel level, Consumer<LevelChunk> out);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();
    private static final java.util.Set<Class<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void register(Source source) {
        SOURCES.add(source);
    }

    public static void forEach(ServerLevel level, Consumer<LevelChunk> out) {
        for (Source s : SOURCES) {
            try {
                s.forEach(level, out);
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(s.getClass())) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Chunks").warn("Chunk source {} failed: {}", s.getClass().getName(), e.toString());
            }
        }
    }
}

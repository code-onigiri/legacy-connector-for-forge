package dev.modding.legacyconnector.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Legacy "this chunk changed, save it" calls (1.12.2 {@code World.markChunkDirty}, 1.7.10 {@code markTileEntityChunkModified}). The old games
 * marked the chunk only when it was loaded and never loaded or waited for one. Modern {@code Level.blockEntityChanged} asks the server for the
 * chunk when a ticket holds it at full status, and on the server thread that waits until the chunk is generated: a mod marking a chunk that is
 * still queued (Thaumcraft 6's aura tick marks the chunks of its aura cells) stopped the server behind the whole generation queue until the
 * watchdog ended it. Here only a chunk that is already loaded is marked; a call from another thread is handed to the server thread.
 */
public final class ChunkSaveMarks {
    private ChunkSaveMarks() {}

    public static void markIfLoaded(Level level, BlockPos pos) {
        if (level == null || pos == null) return;
        if (level instanceof ServerLevel server && !server.getServer().isSameThread()) {
            BlockPos at = pos.immutable();
            server.getServer().execute(() -> mark(server, at));
            return;
        }
        mark(level, pos);
    }

    private static void mark(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) chunk.setUnsaved(true);
    }
}

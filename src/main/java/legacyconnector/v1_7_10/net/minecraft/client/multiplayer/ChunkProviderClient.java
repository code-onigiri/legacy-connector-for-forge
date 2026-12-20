package legacyconnector.v1_7_10.net.minecraft.client.multiplayer;

import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;

/**
 * 1.7.10's client chunk cache, as a view of the 1.21 client level's chunks (the client level keeps them; this answers from it).
 * {@link #unloadQueuedChunks} is 1.7.10's per-tick client chunk pass (relight checks); where a coremod hook stands in for that call
 * ({@code CoremodSitesClient.CLIENT_CHUNK_UPDATES}), the hook's call of it runs 1.21's light update pass.
 */
public class ChunkProviderClient implements IChunkProvider {
    private final World worldObj;

    public ChunkProviderClient(World world) {
        this.worldObj = world;
    }

    @Override
    public boolean chunkExists(int x, int z) {
        return worldObj != null && worldObj.mcc$level() != null && worldObj.chunkExists(x, z);
    }

    @Override
    public Chunk provideChunk(int x, int z) {
        return worldObj == null || worldObj.mcc$level() == null ? null : worldObj.getChunkFromChunkCoords(x, z);
    }

    @Override
    public Chunk loadChunk(int x, int z) {
        return provideChunk(x, z);
    }

    /** The client tick's chunk pass: runs the 1.21 light update pass a coremod hook stands in for (false, as 1.7.10's always answered). */
    @Override
    public boolean unloadQueuedChunks() {
        dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient.runPendingLightUpdates();
        return false;
    }

    @Override
    public boolean canSave() {
        return false;
    }

    @Override
    public String makeString() {
        return "MultiplayerChunkCache: " + getLoadedChunkCount();
    }

    @Override
    public int getLoadedChunkCount() {
        return worldObj != null && worldObj.mcc$level() instanceof net.minecraft.client.multiplayer.ClientLevel level ? level.getChunkSource().getLoadedChunksCount() : 0;
    }
}

package dev.modding.legacyconnector.core;

import java.nio.ByteBuffer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.fml.loading.FMLEnvironment;
import dev.modding.legacyconnector.core.network.LegacyNetwork;
import dev.modding.legacyconnector.core.network.LegacyPayload;

/**
 * Chunks a client keeps although they lie outside its range. 1.7.10's and 1.12's client kept every chunk the server sent until the server took it back;
 * 1.21.1's {@code ClientChunkCache} holds a square around the player and ignores the rest. A chunk such a mod shows a player from afar
 * ({@code PlayerChunkMapEntry.addPlayer}, 1.7.10's {@code PlayerInstance.addPlayer}, {@link ExtraChunkTracking#watch}) is named to the client before it is sent; the client's chunk cache
 * ({@code ClientChunkCacheFarChunksMixin}) keeps the named ones beside its square and treats every other chunk as before.
 */
public final class FarChunks {
    private static final String FAMILY = "far-chunks";

    private FarChunks() {}

    /** Implemented by the client's chunk cache. */
    public interface Keeper {
        void legacyconnector$keepFar(ChunkPos pos, boolean keep);
    }

    private static boolean installed;

    /** Each platform whose mods show far chunks calls it (1.7.10 and older, 1.8.9 to 1.12.2); the first call counts. */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        LegacyNetwork.registerReceiver(FAMILY, (payload, context) -> {
            if (!context.isClientSide() || payload.data().length != Long.BYTES || !FMLEnvironment.dist.isClient()) return;
            ChunkPos pos = new ChunkPos(ByteBuffer.wrap(payload.data()).getLong());
            boolean keep = payload.discriminator() == 1;
            context.enqueueWork(() -> {
                if (context.player().level().getChunkSource() instanceof Keeper keeper) keeper.legacyconnector$keepFar(pos, keep);
            });
        });
    }

    /** Tells the player's client to keep ({@code keep}) or no longer keep the chunk outside its range; a client without the layer is not told. */
    static void tell(ServerPlayer player, long pos, boolean keep) {
        if (player.connection == null || !LegacyNetwork.CHANNEL.isRemotePresent(player.connection.connection)) return;
        LegacyNetwork.sendToPlayer(player, new LegacyPayload(FAMILY, "", keep ? 1 : 0, ByteBuffer.allocate(Long.BYTES).putLong(pos).array()));
    }
}

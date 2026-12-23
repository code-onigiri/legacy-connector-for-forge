package dev.modding.legacyconnector.core.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The packet behind FML's {@code FMLNetworkHandler.getEntitySpawningPacket(entity)}: what a client gets when it starts to see the entity (the spawn
 * packet with the mod's {@code IEntityAdditionalSpawnData}, synched data, passengers). A client that has the entity already replaces it, which is what
 * mods send it for (new spawn data after a change).
 */
public final class SpawnAgain {
    private SpawnAgain() {}

    /** The packet for {@code player}; without one it is made for any player of the entity's level. Null when the entity is not in a server level or nobody is there. */
    public static Packet<? super ClientGamePacketListener> packet(Entity entity, ServerPlayer player) {
        if (entity == null || entity.isRemoved() || !(entity.level() instanceof ServerLevel level)) return null;
        if (player == null) player = level.players().stream().findFirst().orElse(null);
        if (player == null || player.level() != level) return null;
        List<Packet<ClientGamePacketListener>> parts = new ArrayList<>();
        var type = entity.getType();
        new ServerEntity(level, entity, type.updateInterval(), type.trackDeltas(), p -> {})
                .sendPairingData(player, parts::add);
        return new ClientboundBundlePacket(parts);
    }
}

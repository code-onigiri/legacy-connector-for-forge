package dev.modding.legacyconnector.core.network;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.slf4j.LoggerFactory;

/**
 * Routes {@link LegacyPayload}s over a Forge 1.20.1 {@link SimpleChannel} to the legacy family that owns the channel.
 */
public final class LegacyNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static final Map<String, BiConsumer<LegacyPayload, PayloadContext>> RECEIVERS = new ConcurrentHashMap<>();

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("legacyconnector", "legacy"),
            () -> PROTOCOL_VERSION,
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

    private static volatile boolean registered;

    /**
     * The most a client may send in one message. The old versions took 32767 bytes ({@code C17PacketCustomPayload} and its relatives); twice that,
     * because an item or a tag can be a little longer in today's form.
     */
    static final int SERVER_BOUND = 65536;
    private static final PeerNames TOO_LONG = new PeerNames();

    private LegacyNetwork() {}

    public interface PayloadContext {
        void enqueueWork(Runnable task);
        Player player();
        boolean isClientSide();
        void reply(LegacyPayload reply);
        default net.minecraft.network.Connection connection() { return null; }
    }

    public static synchronized void init() {
        if (registered) return;
        registered = true;
        CHANNEL.registerMessage(0, LegacyPayload.class, LegacyPayload::encode, LegacyPayload::decode, LegacyNetwork::handle);
    }

    public static void registerReceiver(String version, BiConsumer<LegacyPayload, PayloadContext> receiver) {
        var previous = RECEIVERS.put(version, receiver);
        if (previous != null && previous != receiver) {
            LoggerFactory.getLogger("LegacyConnector/network").error(
                    "Two receivers registered for legacy payload family {}; the earlier one no longer gets its packets", version);
        }
    }

    private static void handle(LegacyPayload payload, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        var receiver = RECEIVERS.get(payload.version());
        if (receiver == null) {
            LoggerFactory.getLogger("LegacyConnector/Network").debug("Dropping legacy message for unknown family {}", PeerNames.shown(payload.version()));
            ctx.setPacketHandled(true);
            return;
        }
        boolean clientSide = ctx.getDirection() == NetworkDirection.PLAY_TO_CLIENT;
        if (!clientSide && payload.data().length > SERVER_BOUND) {
            if (TOO_LONG.first(payload.version() + " " + payload.channel()))
                LoggerFactory.getLogger("LegacyConnector/Network").warn("Dropped {} bytes from a client on legacy channel {} ({})",
                        payload.data().length, PeerNames.shown(payload.channel()), payload.version());
            ctx.setPacketHandled(true);
            return;
        }
        PayloadContext wrapped = new PayloadContext() {
            @Override
            public void enqueueWork(Runnable task) {
                ctx.enqueueWork(task);
            }

            @Override
            public Player player() {
                if (clientSide) {
                    return DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> ClientPlayerAccess::player);
                }
                return ctx.getSender();
            }

            @Override
            public boolean isClientSide() {
                return clientSide;
            }

            @Override
            public void reply(LegacyPayload reply) {
                if (clientSide) {
                    sendToServer(reply);
                } else {
                    ServerPlayer sender = ctx.getSender();
                    if (sender != null) sendToPlayer(sender, reply);
                }
            }

            @Override
            public net.minecraft.network.Connection connection() {
                return ctx.getNetworkManager();
            }
        };
        receiver.accept(payload, wrapped);
        ctx.setPacketHandled(true);
    }

    public static void sendToServer(LegacyPayload payload) {
        CHANNEL.sendToServer(payload);
    }

    public static void sendToPlayer(ServerPlayer player, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    public static void sendToAll(LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), payload);
    }

    public static void sendToAllPlayers(LegacyPayload payload) {
        sendToAll(payload);
    }

    public static void sendToDimension(ResourceKey<Level> dimension, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(() -> dimension), payload);
    }

    public static void sendToPlayersInDimension(net.minecraft.server.level.ServerLevel level, LegacyPayload payload) {
        sendToDimension(level.dimension(), payload);
    }

    public static void sendToNear(net.minecraft.server.level.ServerLevel level, double x, double y, double z, double radius, LegacyPayload payload) {
        if (CHANNEL != null && level != null) {
            CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, radius, level.dimension())), payload);
        }
    }

    public static net.minecraft.network.protocol.Packet<?> toVanillaClientPacket(LegacyPayload payload) {
        return CHANNEL == null ? null : CHANNEL.toVanillaPacket(payload, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static net.minecraft.network.protocol.Packet<?> toVanillaServerPacket(LegacyPayload payload) {
        return CHANNEL == null ? null : CHANNEL.toVanillaPacket(payload, NetworkDirection.PLAY_TO_SERVER);
    }

    public static void sendToNear(double x, double y, double z, double range, ResourceKey<Level> dimension, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, range, dimension)), payload);
    }

    public static void sendToTrackingEntity(Entity entity, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), payload);
    }

    public static void sendToPlayersTrackingEntity(Entity entity, LegacyPayload payload) {
        sendToTrackingEntity(entity, payload);
    }

    public static void sendToTrackingEntityAndSelf(Entity entity, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), payload);
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, LegacyPayload payload) {
        sendToTrackingEntityAndSelf(entity, payload);
    }

    public static void sendToTrackingChunk(LevelChunk chunk, LegacyPayload payload) {
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), payload);
    }

    public static void sendToPlayersTrackingChunk(net.minecraft.server.level.ServerLevel level, net.minecraft.world.level.ChunkPos pos, LegacyPayload payload) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk != null) sendToTrackingChunk(chunk, payload);
    }

    private static final class ClientPlayerAccess {
        static Player player() {
            return net.minecraft.client.Minecraft.getInstance().player;
        }
    }
}

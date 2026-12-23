package dev.modding.legacyconnector.v1_7_10.bridge;

import dev.modding.legacyconnector.core.flags.Flags;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_7_10.cpw.mods.fml.common.network.simpleimpl.MessageContext;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
import dev.modding.legacyconnector.core.network.LegacyNetwork;
import net.minecraftforge.server.ServerLifecycleHooks;
import dev.modding.legacyconnector.core.network.LegacyNetwork;
import dev.modding.legacyconnector.core.network.LegacyPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10 SimpleNetworkWrapper channels over {@link LegacyPayload}. Legacy handlers ran on the Netty thread and
 * frequently touched the world from there; here they run on the main thread, which is what they should have done.
 */
public final class NetworkBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Network");
    /** {@code -Dlegacyconnector.traceMessages=true}: log (the first 400) legacy messages as they arrive, to tell "never sent" from "handler did nothing". */
    public static volatile boolean TRACE = Flags.TRACE_MESSAGES.on();
    private static int traced;
    private static final String VERSION = "1.7.10";
    private static final Map<String, Channel> CHANNELS = new ConcurrentHashMap<>();

    static {
        LegacyNetwork.registerReceiver(VERSION, NetworkBridge::receive);
    }

    private NetworkBridge() {}

    public static Channel channel(String name) {
        return CHANNELS.computeIfAbsent(name, Channel::new);
    }

    /**
     * A channel message a tile's description packet carried ({@code getDescriptionPacket} returning {@code wrapper.getPacketFrom(message)}: OpenModularTurrets'
     * turret bases, Minechem's decomposer): handled by the channel's client handler on the client thread, as FML did when that packet arrived. No reply.
     */
    public static void deliverToClient(String channelName, int discriminator, byte[] data) {
        Channel channel = CHANNELS.get(channelName);
        if (channel == null) {
            LOG.debug("Description message on unknown legacy channel {}", channelName);
            return;
        }
        channel.handleClient(new LegacyPayload(VERSION, channelName, discriminator, data));
    }

    private static void receive(LegacyPayload payload, LegacyNetwork.PayloadContext context) {
        Channel channel = CHANNELS.get(payload.channel());
        if (channel == null) {
            LOG.debug("Message on unknown legacy channel {}", dev.modding.legacyconnector.core.network.PeerNames.shown(payload.channel()));
            return;
        }
        context.enqueueWork(() -> channel.handle(payload, context));
    }

    public static final class Channel {
        private final String name;
        private final Map<Integer, Class<? extends IMessage>> types = new ConcurrentHashMap<>();
        private final Map<Class<?>, Integer> discriminators = new ConcurrentHashMap<>();
        private final Map<Integer, IMessageHandler<IMessage, IMessage>> serverHandlers = new ConcurrentHashMap<>();
        private final Map<Integer, IMessageHandler<IMessage, IMessage>> clientHandlers = new ConcurrentHashMap<>();
        /**
         * The same handlers by message class. FML picked the handler of a message by its class and the side it arrives on; the discriminator only named the
         * class. A mod that registers one class for both sides ({@code registerMessage(C, C, 5, CLIENT)} and {@code (C, C, 6, SERVER)}, Legends'
         * {@code registerPacket}) gives the class two ids, and the message travels under one of them.
         */
        private final Map<Class<?>, IMessageHandler<IMessage, IMessage>> serverByType = new ConcurrentHashMap<>();
        private final Map<Class<?>, IMessageHandler<IMessage, IMessage>> clientByType = new ConcurrentHashMap<>();
        private final dev.modding.legacyconnector.core.network.PeerNames unhandled = new dev.modding.legacyconnector.core.network.PeerNames();

        Channel(String name) {
            this.name = name;
        }

        @SuppressWarnings("unchecked")
        public void register(int discriminator, Class<? extends IMessage> type, IMessageHandler<?, ?> handler, Side side) {
            types.put(discriminator, type);
            discriminators.putIfAbsent(type, discriminator);
            (side == Side.SERVER ? serverHandlers : clientHandlers).put(discriminator, (IMessageHandler<IMessage, IMessage>) handler);
            (side == Side.SERVER ? serverByType : clientByType).put(type, (IMessageHandler<IMessage, IMessage>) handler);
        }

        private LegacyPayload encode(IMessage message) {
            Integer d = discriminators.get(message.getClass());
            // a subclass of a registered message travels as the registered type (MCHeli registers W_PacketBase and sends its subclasses)
            for (Class<?> c = message.getClass().getSuperclass(); d == null && c != null && c != Object.class; c = c.getSuperclass()) d = discriminators.get(c);
            if (d == null) throw new IllegalArgumentException("Message " + message.getClass().getName() + " is not registered on channel " + name);
            ByteBuf buf = dev.modding.legacyconnector.core.network.LegacyBuffers.buffer();
            message.toBytes(buf);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new LegacyPayload(VERSION, name, d, data);
        }

        /** The payload a message travels in (for {@code SimpleNetworkWrapper.getPacketFrom}). */
        public LegacyPayload payload(IMessage message) {
            return encode(message);
        }

        void handleClient(LegacyPayload payload) {
            var handler = clientHandlers.get(payload.discriminator());
            Class<? extends IMessage> type = types.get(payload.discriminator());
            if (handler == null && type != null) handler = clientByType.get(type);
            if (handler == null || type == null) {
                dev.modding.legacyconnector.core.degraded.Ledgers.packetDropped("no client handler", name, "#" + payload.discriminator());
                if (unhandled.first("false:" + payload.discriminator())) {
                    LOG.warn("Legacy message #{} ({}) in a tile description on channel {} has no client handler: dropped", payload.discriminator(),
                            type == null ? "unknown type" : type.getName(), name);
                }
                return;
            }
            try {
                var ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                IMessage message = ctor.newInstance();
                message.fromBytes(dev.modding.legacyconnector.core.network.LegacyBuffers.message(payload.discriminator(), payload.data()));
                handler.onMessage(message, new MessageContext(Side.CLIENT, null));
            } catch (Exception e) {
                dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("legacy network message handler", type, e);
                LOG.error("Legacy description message {} on channel {} failed", type.getName(), name, e);
            }
        }

        void handle(LegacyPayload payload, LegacyNetwork.PayloadContext context) {
            boolean toServer = context.player() instanceof ServerPlayer;
            var handler = (toServer ? serverHandlers : clientHandlers).get(payload.discriminator());
            Class<? extends IMessage> type = types.get(payload.discriminator());
            if (handler == null && type != null) handler = (toServer ? serverByType : clientByType).get(type);
            if (handler == null || type == null) {
                dev.modding.legacyconnector.core.degraded.Ledgers.packetDropped(toServer ? "no server handler" : "no client handler", name, "#" + payload.discriminator());
                if (unhandled.first(toServer + ":" + payload.discriminator())) {
                    LOG.warn("Legacy message #{} ({}) arrived {} on channel {}, which has no handler for it: dropped", payload.discriminator(),
                            type == null ? "unknown type" : type.getName(), toServer ? "at the server" : "at the client", name);
                }
                return;
            }
            try {
                var ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                IMessage message = ctor.newInstance();
                message.fromBytes(dev.modding.legacyconnector.core.network.LegacyBuffers.message(payload.discriminator(), payload.data()));
                MessageContext ctx = toServer
                        ? new MessageContext(Side.SERVER, new NetHandlerPlayServer((EntityPlayerMP) EntityBridge.wrap(context.player())))
                        : new MessageContext(Side.CLIENT, null);
                if (TRACE && traced++ < 400) LOG.info("Legacy message {} on channel {} arrived {} (player {})", type.getName(), name, toServer ? "at the server" : "at the client", context.player().getName().getString());
                // a player's packet is one explicit action: the server-side handler's reads load chunks as in 1.7.10 (LOTR's map travel
                // reads the destination's surface height before it moves the player)
                IMessage[] reply0 = new IMessage[1];
                var h = handler;
                if (toServer) legacyconnector.v1_7_10.net.minecraft.world.World.mcc$loadingReads(() -> reply0[0] = h.onMessage(message, ctx));
                else reply0[0] = handler.onMessage(message, ctx);
                IMessage reply = reply0[0];
                if (reply != null) context.reply(encode(reply));
            } catch (Exception e) {
                dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("legacy network message handler", type, e);
                LOG.error("Legacy message {} on channel {} failed", type.getName(), name, e);
            }
        }

        public void sendToServer(IMessage message) {
            if (TRACE && traced++ < 400) LOG.info("Legacy message {} on channel {} sent to the server", message.getClass().getName(), name);
            LegacyPayload payload = encode(message);
            // A mod's mob that "sends to the server" from its own server-side tick (Advanced Lightsabers' Sith ghost throwing its saber): FML's
            // integrated server looped such a message back through the client's channel; the modern client-to-server send throws on the server.
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null && server.isSameThread()) {
                var players = server.getPlayerList().getPlayers();
                if (players.isEmpty()) return;
                handleLocally(payload, players.get(0));
                return;
            }
            dev.modding.legacyconnector.core.network.LegacyNetwork.sendToServer(payload);
        }

        private void handleLocally(LegacyPayload payload, ServerPlayer player) {
            var handler = serverHandlers.get(payload.discriminator());
            Class<? extends IMessage> type = types.get(payload.discriminator());
            if (handler == null && type != null) handler = serverByType.get(type);
            if (handler == null || type == null) return;
            try {
                var ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                IMessage message = ctor.newInstance();
                message.fromBytes(dev.modding.legacyconnector.core.network.LegacyBuffers.message(payload.discriminator(), payload.data()));
                handler.onMessage(message, new MessageContext(Side.SERVER, new NetHandlerPlayServer((EntityPlayerMP) EntityBridge.wrap(player))));
            } catch (Exception e) {
                dev.modding.legacyconnector.core.degraded.Ledgers.swallowed("legacy network message handler", type, e);
                LOG.error("Legacy message {} on channel {} failed", type.getName(), name, e);
            }
        }

        public void sendTo(IMessage message, ServerPlayer player) {
            dev.modding.legacyconnector.core.network.LegacyNetwork.sendToPlayer(player, encode(message));
        }

        public void sendToAll(IMessage message) {
            dev.modding.legacyconnector.core.network.LegacyNetwork.sendToAllPlayers(encode(message));
        }

        public void sendToDimension(IMessage message, int dimension) {
            var server = ServerLifecycleHooks.getCurrentServer();
            ServerLevel level = server == null ? null : DimensionBridge.loaded(server, dimension);
            if (level != null) dev.modding.legacyconnector.core.network.LegacyNetwork.sendToPlayersInDimension(level, encode(message));
        }

        public void sendToAllAround(IMessage message, int dimension, double x, double y, double z, double range) {
            var server = ServerLifecycleHooks.getCurrentServer();
            ServerLevel level = server == null ? null : DimensionBridge.loaded(server, dimension);
            if (level != null) dev.modding.legacyconnector.core.network.LegacyNetwork.sendToNear(level, x, y, z, range, encode(message));
        }
    }
}

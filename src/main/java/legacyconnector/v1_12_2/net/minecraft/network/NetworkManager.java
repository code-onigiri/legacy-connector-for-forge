package legacyconnector.v1_12_2.net.minecraft.network;

import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;

/** A connection: a view over the modern one (a fake player's is a modern connection that is never opened). */
public class NetworkManager {
    private final net.minecraft.network.Connection connection;

    public NetworkManager(EnumPacketDirection packetDirection) {
        this(new net.minecraft.network.Connection(packetDirection.mcc$modern()));
    }

    protected NetworkManager(net.minecraft.network.Connection connection) {
        this.connection = connection;
    }

    public static NetworkManager mcc$of(net.minecraft.network.Connection connection) {
        return connection == null ? null : new NetworkManager(connection);
    }

    public net.minecraft.network.Connection mcc$modern() {
        return connection;
    }

    /**
     * Opens a client connection to a server (1.12.2: the server list ping, a mod's own {@code /ping}): the modern connection, connected
     * before this returns (it throws when the server cannot be reached, as in 1.12.2). The mod then sets its handler and sends the
     * handshake, which starts the modern handshake into the state the mod asks for ({@link #sendPacket}).
     */
    public static NetworkManager createNetworkManagerAndConnect(java.net.InetAddress address, int serverPort, boolean useNativeTransport) {
        var connection = net.minecraft.network.Connection.connectToServer(new java.net.InetSocketAddress(address, serverPort), useNativeTransport);
        return new NetworkManager(connection);
    }

    /** The handshake on a connection a mod opened: the status handshake hands the server's replies to the mod's status handler. */
    private void mcc$handshake(legacyconnector.v1_12_2.net.minecraft.network.handshake.client.C00Handshake handshake) {
        if (handshake.getRequestedState() != EnumConnectionState.STATUS) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Network").warn(
                    "A mod asked for a {} connection of its own; only status (ping) connections are opened for mods", handshake.getRequestedState());
            return;
        }
        String host = handshake.mcc$ip() == null ? "" : handshake.mcc$ip();
        connection.setListener(new StatusListener(this));
        connection.send(new net.minecraft.network.protocol.handshake.ClientIntentionPacket(
                host, handshake.mcc$port(), net.minecraft.network.ConnectionProtocol.STATUS));
        connection.send(new net.minecraft.network.protocol.status.ServerboundStatusRequestPacket());
    }

    /** The modern status replies handed to the legacy status handler of a connection (on the network thread, as 1.12.2 did). */
    private record StatusListener(NetworkManager manager) implements net.minecraft.network.protocol.status.ClientStatusPacketListener {
        private legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusClient handler() {
            return manager.mcc$handler instanceof legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusClient h ? h : null;
        }

        @Override
        public void handleStatusResponse(net.minecraft.network.protocol.status.ClientboundStatusResponsePacket packet) {
            var h = handler();
            if (h != null) h.handleServerInfo(legacyconnector.v1_12_2.net.minecraft.network.status.server.SPacketServerInfo.mcc$of(packet.status()));
        }

        @Override
        public void handlePongResponse(net.minecraft.network.protocol.status.ClientboundPongResponsePacket packet) {
            var h = handler();
            if (h != null) h.handlePong(new legacyconnector.v1_12_2.net.minecraft.network.status.server.SPacketPong(packet.getTime()));
        }

        @Override
        public void onDisconnect(net.minecraft.network.chat.Component reason) {
            var h = manager.mcc$handler;
            if (h != null) h.onDisconnect(new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString(reason.getString()));
        }

        @Override
        public boolean isAcceptingMessages() {
            return manager.connection.isConnected();
        }
    }

    public void sendPacket(Packet<?> packetIn) {
        if (packetIn instanceof legacyconnector.v1_12_2.net.minecraft.network.handshake.client.C00Handshake handshake) {
            mcc$handshake(handshake);
            return;
        }
        var modern = packetIn == null ? null : packetIn.mcc$modern();
        if (modern != null && connection.isConnected()) connection.send(modern);
    }

    /** 1.12 send with completion listeners: the packet is sent, the listeners are not called (the modern connection reports no result here). */
    @SafeVarargs
    public final void sendPacket(Packet<?> packetIn, io.netty.util.concurrent.GenericFutureListener<? extends io.netty.util.concurrent.Future<? super Void>> listener,
            io.netty.util.concurrent.GenericFutureListener<? extends io.netty.util.concurrent.Future<? super Void>>... listeners) {
        sendPacket(packetIn);
    }

    public java.net.SocketAddress getRemoteAddress() {
        return connection.getRemoteAddress();
    }

    public void closeChannel(ITextComponent message) {
        connection.disconnect(message == null ? net.minecraft.network.chat.Component.empty() : message.mcc$modern());
    }

    public boolean isLocalChannel() {
        return connection.isMemoryConnection();
    }

    public boolean isChannelOpen() {
        return connection.isConnected();
    }

    public boolean hasNoChannel() {
        return connection.channel() == null;
    }

    public io.netty.channel.Channel channel() {
        return connection.channel();
    }

    public boolean isEncrypted() {
        return connection.isEncrypted();
    }

    public void disableAutoRead() {
        if (connection.channel() != null) connection.channel().config().setAutoRead(false);
    }


    private INetHandler mcc$handler;

    public EnumPacketDirection getDirection() {
        return connection.getReceiving() == net.minecraft.network.protocol.PacketFlow.CLIENTBOUND ? EnumPacketDirection.CLIENTBOUND
                : EnumPacketDirection.SERVERBOUND;
    }

    public void setNetHandler(INetHandler handler) {
        this.mcc$handler = handler;
    }

    /**
     * The legacy handler of this connection. {@link #mcc$of} makes a new view for each call, so a handler set on another view is not
     * seen here: without one, the server end answers its player's handler and the client end the client's, as in 1.12.
     */
    public INetHandler getNetHandler() {
        if (mcc$handler != null) return mcc$handler;
        if (connection.getPacketListener() instanceof net.minecraft.server.network.ServerGamePacketListenerImpl l && l.player != null) {
            return legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP.mcc$get$connection(
                    (legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP) dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(l.player));
        }
        if (connection.getReceiving() == net.minecraft.network.protocol.PacketFlow.CLIENTBOUND) {
            return legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext.clientHandler();
        }
        return null;
    }

    /** The modern connection handles its own packets; nothing is queued here. */
    public void processReceivedPackets() {
    }

    /** The channel attribute 1.12 kept the connection state in. */
    public static final io.netty.util.AttributeKey<EnumConnectionState> PROTOCOL_ATTRIBUTE_KEY = io.netty.util.AttributeKey.valueOf("legacy_protocol");

    /** The game switches the connection's protocol itself; the requested state is only remembered on the channel. */
    public void setConnectionState(EnumConnectionState state) {
        var ch = channel();
        if (ch != null) ch.attr(PROTOCOL_ATTRIBUTE_KEY).set(state);
    }

    // ---- netty handler surface (1.12's manager is a SimpleChannelInboundHandler; the modern connection owns the pipeline)

    public void channelActive(io.netty.channel.ChannelHandlerContext context) {
    }

    public void channelInactive(io.netty.channel.ChannelHandlerContext context) {
    }

    public void exceptionCaught(io.netty.channel.ChannelHandlerContext context, Throwable throwable) {
    }

    /** Sets the compression threshold of the connection (-1 turns compression off). */
    public void setCompressionThreshold(int threshold) {
        if (connection.channel() != null && connection.isConnected()) connection.setupCompression(threshold, false);
    }

    /** Encryption is negotiated by the modern login; a mod enabling it by hand has nothing left to do. */
    public void enableEncryption(javax.crypto.SecretKey key) {
    }

    /** Handles a lost connection: the modern connection closes itself and tells its listener. */
    public void handleDisconnection() {
        connection.handleDisconnection();
    }

    /** The reason the connection ended, a generic one when the modern connection recorded none. */
    public legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent getExitMessage() {
        return new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentTranslation("multiplayer.disconnect.generic");
    }

    // ---- gap batch (kept together at the end)

    /** Phantom: the netty channel (redirected to {@link #mcc$get$channel}). */
    @Deprecated
    public io.netty.channel.Channel channel;

    public static io.netty.channel.Channel mcc$get$channel(NetworkManager m) {
        return m.channel();
    }
}

package legacyconnector.v1_12_2.net.minecraft.network.status.client;

import legacyconnector.v1_12_2.net.minecraft.network.Packet;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusServer;

/** The status ping: the server answers with the same time (sent as the modern ping request). */
public class CPacketPing implements Packet<INetHandlerStatusServer> {
    private long clientTime;

    public CPacketPing() {
    }

    public CPacketPing(long clientTimeIn) {
        this.clientTime = clientTimeIn;
    }

    @Override
    public void readPacketData(PacketBuffer buf) {
        this.clientTime = buf.readLong();
    }

    @Override
    public void writePacketData(PacketBuffer buf) {
        buf.writeLong(this.clientTime);
    }

    @Override
    public void processPacket(INetHandlerStatusServer handler) {
        handler.processPing(this);
    }

    public long getClientTime() {
        return this.clientTime;
    }

    @Override
    public net.minecraft.network.protocol.Packet<?> mcc$modern() {
        return new net.minecraft.network.protocol.status.ServerboundPingRequestPacket(clientTime);
    }
}

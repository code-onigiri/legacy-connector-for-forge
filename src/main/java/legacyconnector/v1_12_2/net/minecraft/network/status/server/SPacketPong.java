package legacyconnector.v1_12_2.net.minecraft.network.status.server;

import legacyconnector.v1_12_2.net.minecraft.network.Packet;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusClient;

/** The server's answer to a status ping (the modern pong). */
public class SPacketPong implements Packet<INetHandlerStatusClient> {
    private long clientTime;

    public SPacketPong() {
    }

    public SPacketPong(long clientTimeIn) {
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
    public void processPacket(INetHandlerStatusClient handler) {
        handler.handlePong(this);
    }

    /** The time the ping carried (1.12.2 kept it private; the layer reads it). */
    public long mcc$clientTime() {
        return clientTime;
    }
}

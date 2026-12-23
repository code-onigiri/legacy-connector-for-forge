package legacyconnector.v1_12_2.net.minecraft.network.status.client;

import legacyconnector.v1_12_2.net.minecraft.network.Packet;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusServer;

/** The server list query (sent as the modern status request). */
public class CPacketServerQuery implements Packet<INetHandlerStatusServer> {
    @Override
    public void readPacketData(PacketBuffer buf) {
    }

    @Override
    public void writePacketData(PacketBuffer buf) {
    }

    @Override
    public void processPacket(INetHandlerStatusServer handler) {
        handler.processServerQuery(this);
    }

    @Override
    public net.minecraft.network.protocol.Packet<?> mcc$modern() {
        return new net.minecraft.network.protocol.status.ServerboundStatusRequestPacket();
    }
}

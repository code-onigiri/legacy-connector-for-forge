package legacyconnector.v1_12_2.net.minecraft.network.status;

import legacyconnector.v1_12_2.net.minecraft.network.INetHandler;
import legacyconnector.v1_12_2.net.minecraft.network.status.client.CPacketPing;
import legacyconnector.v1_12_2.net.minecraft.network.status.client.CPacketServerQuery;

/** The server end of a status (server list ping) connection: the modern server answers these itself. */
public interface INetHandlerStatusServer extends INetHandler {
    void processPing(CPacketPing packetIn);

    void processServerQuery(CPacketServerQuery packetIn);
}

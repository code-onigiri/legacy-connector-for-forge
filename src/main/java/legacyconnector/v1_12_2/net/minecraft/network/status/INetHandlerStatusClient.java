package legacyconnector.v1_12_2.net.minecraft.network.status;

import legacyconnector.v1_12_2.net.minecraft.network.INetHandler;
import legacyconnector.v1_12_2.net.minecraft.network.status.server.SPacketPong;
import legacyconnector.v1_12_2.net.minecraft.network.status.server.SPacketServerInfo;

/** The client end of a status (server list ping) connection. */
public interface INetHandlerStatusClient extends INetHandler {
    void handleServerInfo(SPacketServerInfo packetIn);

    void handlePong(SPacketPong packetIn);
}

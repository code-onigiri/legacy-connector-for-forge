package legacyconnector.v1_12_2.net.minecraft.network.status.server;

import legacyconnector.v1_12_2.net.minecraft.network.Packet;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import legacyconnector.v1_12_2.net.minecraft.network.status.INetHandlerStatusClient;

/** The server-list reply packet (the modern status response; mods also use its shared {@code GSON} to parse JSON). */
public class SPacketServerInfo implements Packet<INetHandlerStatusClient> {
    public static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder().create();
    /** The modern status this reply carries (players, version, description), or null. */
    private Object mcc$status;

    public SPacketServerInfo() {
    }

    /** The reply carrying a modern server status. */
    public static SPacketServerInfo mcc$of(Object modernStatus) {
        SPacketServerInfo p = new SPacketServerInfo();
        p.mcc$status = modernStatus;
        return p;
    }

    /** The modern server status of this reply ({@code net.minecraft.network.protocol.status.ServerStatus}), or null. */
    public Object mcc$status() {
        return mcc$status;
    }

    @Override
    public void readPacketData(PacketBuffer buf) {
    }

    @Override
    public void writePacketData(PacketBuffer buf) {
    }

    @Override
    public void processPacket(INetHandlerStatusClient handler) {
        handler.handleServerInfo(this);
    }
}

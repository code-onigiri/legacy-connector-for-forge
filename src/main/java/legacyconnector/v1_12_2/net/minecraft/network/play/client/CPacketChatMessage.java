package legacyconnector.v1_12_2.net.minecraft.network.play.client;

import java.io.IOException;
import legacyconnector.v1_12_2.net.minecraft.network.Packet;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import legacyconnector.v1_12_2.net.minecraft.network.play.INetHandlerPlayServer;

/**
 * A chat line or command the player sent (1.8's {@code C01PacketChatMessage}). It has no single modern packet: commands and chat are separate, and
 * chat is signed by the connection, so {@code NetHandlerPlayClient.sendPacket} hands the text to the connection instead.
 */
public class CPacketChatMessage implements Packet<INetHandlerPlayServer> {
    private String message;

    public CPacketChatMessage() {
    }

    public CPacketChatMessage(String message) {
        this.message = message.length() > 256 ? message.substring(0, 256) : message;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public void readPacketData(PacketBuffer buf) throws IOException {
        message = buf.readString(256);
    }

    @Override
    public void writePacketData(PacketBuffer buf) throws IOException {
        buf.writeString(message);
    }

    @Override
    public void processPacket(INetHandlerPlayServer handler) {
        handler.processChatMessage(this);
    }
}

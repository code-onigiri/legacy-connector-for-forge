package legacyconnector.v1_7_10.net.minecraft.network.play.client;

import java.io.IOException;
import legacyconnector.v1_7_10.net.minecraft.network.INetHandler;
import legacyconnector.v1_7_10.net.minecraft.network.Packet;
import legacyconnector.v1_7_10.net.minecraft.network.PacketBuffer;

/** A chat line or command the player sent; the modern connection signs and sends the text. */
public class C01PacketChatMessage extends Packet {
    private String message;

    public C01PacketChatMessage() {
    }

    public C01PacketChatMessage(String message) {
        this.message = message.length() > 100 ? message.substring(0, 100) : message;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public void readPacketData(PacketBuffer data) throws IOException {
        message = data.readStringFromBuffer(100);
    }

    @Override
    public void writePacketData(PacketBuffer data) throws IOException {
        data.writeStringToBuffer(message);
    }

    @Override
    public void processPacket(INetHandler handler) {
        if (handler instanceof legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer server) server.processChatMessage(this);
    }

    @Override
    public String serialize() {
        return String.format("message='%s'", message);
    }

    @Override
    public void mcc$sendToServer() {
        dev.modding.legacyconnector.v1_7_10.client.ClientNetwork1710.chat(message);
    }
}

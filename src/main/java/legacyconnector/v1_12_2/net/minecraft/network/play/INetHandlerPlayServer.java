package legacyconnector.v1_12_2.net.minecraft.network.play;

import legacyconnector.v1_12_2.net.minecraft.network.INetHandler;

/** The server's handler of a player's packets. */
public interface INetHandlerPlayServer extends INetHandler {
    /** A chat line or command of the player. */
    default void processChatMessage(legacyconnector.v1_12_2.net.minecraft.network.play.client.CPacketChatMessage packet) {
    }
}

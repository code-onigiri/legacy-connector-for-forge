package dev.modding.legacyconnector.core;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;

/** The server side of a chat line that reached it through a mod's own packet, not the game's (signed) one. */
public final class TypedChat {
    private TypedChat() {}

    /** The text without the blanks around it and with single blanks inside (the legacy handler normalized it), or null when it may not be sent. */
    static String clean(String message) {
        if (message == null) return null;
        String text = message.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return null;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' || c < ' ' || c == 127) return null;
        }
        return text;
    }

    /** Runs a command with the player's own rights, or says the line to everyone (after the chat events). */
    public static void process(ServerPlayer player, String message) {
        String text = clean(message);
        if (player == null || text == null) return;
        var server = player.server;
        server.execute(() -> {
            if (text.startsWith("/")) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), text);
                return;
            }
            Component line = net.minecraftforge.common.ForgeHooks.onServerChatSubmittedEvent(player, text, Component.literal(text));
            if (line == null) return;
            var signed = PlayerChatMessage.unsigned(player.getUUID(), text).withUnsignedContent(line);
            server.getPlayerList().broadcastChatMessage(signed, player, ChatType.bind(ChatType.CHAT, player));
        });
    }
}

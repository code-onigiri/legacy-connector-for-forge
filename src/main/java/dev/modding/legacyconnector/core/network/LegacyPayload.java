package dev.modding.legacyconnector.core.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Carrier for every legacy network message on Forge 1.20.1: which legacy family and channel
 * it belongs to, the legacy discriminator, and the raw bytes the legacy message serialized itself into.
 */
public record LegacyPayload(String version, String channel, int discriminator, byte[] data) {
    private static final int MAX_FAMILY = 64;
    private static final int MAX_CHANNEL = 4096;

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(version, MAX_FAMILY);
        buf.writeUtf(channel, MAX_CHANNEL);
        buf.writeVarInt(discriminator);
        buf.writeByteArray(data);
    }

    public static LegacyPayload decode(FriendlyByteBuf buf) {
        String version = buf.readUtf(MAX_FAMILY);
        String channel = buf.readUtf(MAX_CHANNEL);
        int discriminator = buf.readVarInt();
        byte[] data = buf.readByteArray();
        return new LegacyPayload(version, channel, discriminator, data);
    }
}

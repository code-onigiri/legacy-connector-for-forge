package dev.modding.legacyconnector.core.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class LegacyPayloadLimitsTest {

    @Test
    void messagesPassTheCodecUnchanged() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        var sent = new LegacyPayload("1.12.2-fml", "c".repeat(2000), -7, new byte[100_000]);
        sent.encode(buf);
        var got = LegacyPayload.decode(buf);
        assertEquals(sent.version(), got.version());
        assertEquals(sent.channel(), got.channel());
        assertEquals(-7, got.discriminator());
        assertArrayEquals(sent.data(), got.data());
    }

    @Test
    void namesHaveALength() {
        for (int[] lengths : new int[][] {{65, 5}, {5, 4097}}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeUtf("f".repeat(lengths[0]));
            buf.writeUtf("c".repeat(lengths[1]));
            buf.writeVarInt(0);
            buf.writeByteArray(new byte[0]);
            assertThrows(RuntimeException.class, () -> LegacyPayload.decode(buf));
        }
    }
}

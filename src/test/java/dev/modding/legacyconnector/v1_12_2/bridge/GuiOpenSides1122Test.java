package dev.modding.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;
import net.minecraft.network.protocol.PacketFlow;
import dev.modding.legacyconnector.core.network.LegacyNetwork.PayloadContext;
import org.junit.jupiter.api.Test;
import dev.modding.legacyconnector.core.network.LegacyPayload;

/** A GUI message is for the client: one sent to the server (an integrated server runs in a client's game) queues nothing. */
class GuiOpenSides1122Test {
    private static int queued(BiConsumer<LegacyPayload, PayloadContext> receiver, PacketFlow flow) {
        int[] queued = new int[1];
        var context = (PayloadContext) java.lang.reflect.Proxy.newProxyInstance(GuiOpenSides1122Test.class.getClassLoader(), new Class<?>[] {PayloadContext.class},
                (p, m, a) -> switch (m.getName()) {
                    case "isClientSide" -> flow == PacketFlow.CLIENTBOUND;
                    case "enqueueWork" -> {
                        queued[0]++;
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        receiver.accept(new LegacyPayload("f", "manual", 0, new byte[] {0, 0, 0, 1}), context);
        return queued[0];
    }

    @Test
    void onlyTheServersMessagesOpenAGui() {
        assertEquals(1, queued(GuiBridge1122::receive, PacketFlow.CLIENTBOUND));
        assertEquals(0, queued(GuiBridge1122::receive, PacketFlow.SERVERBOUND));
    }

    @Test
    void aModIdIsReadWithinItsMessage() {
        byte[] id = "somemod".getBytes(StandardCharsets.UTF_8);
        assertEquals("somemod", GuiBridge1122.readModId(Unpooled.buffer().writeInt(id.length).writeBytes(id).writeInt(1)));
        for (int length : new int[] {-1, 8, 5000, Integer.MAX_VALUE}) assertNull(GuiBridge1122.readModId(Unpooled.buffer().writeInt(length).writeBytes(id)));
        assertNull(GuiBridge1122.readModId(Unpooled.buffer().writeByte(1)));
    }
}

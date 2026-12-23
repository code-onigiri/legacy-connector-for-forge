package dev.modding.legacyconnector.v1_12_2.advancement;

import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.advancements.DisplayInfo;
import legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import dev.modding.legacyconnector.core.network.LegacyNetwork;
import dev.modding.legacyconnector.core.network.LegacyPayload;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.12's advancement packet carried each display as its DisplayInfo wrote itself, and a coremod could read a mod's own display class back on the
 * client (the hook in Advancement.Builder.readFrom, {@link CoremodSitesGame1122b#DISPLAY_READ}). 1.20.1 sends its own display. Where that hook is
 * listed, the server sends the displays mods built ({@link BuiltAdvancements1122#displays}), each written by the mod's object, when a player joins
 * and after each reload; the client reads them through the hook (else 1.12's DisplayInfo.read), and the legacy view of the advancement returns them.
 */
public final class AdvancementDisplays1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Advancements1122");
    private static final String FAMILY = "advancement-displays-1.12.2";
    private static volatile boolean installed;

    private AdvancementDisplays1122() {}

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        LegacyNetwork.registerReceiver(FAMILY, (payload, context) -> {
            if (!context.isClientSide()) return;
            byte[] data = payload.data();
            context.enqueueWork(() -> BuiltAdvancements1122.received(read(data)));
        });
        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> {
            if (!CoremodSitesGame1122b.DISPLAY_READ.listed()) return;
            if (e.getPlayer() != null) send(e.getPlayer());
            else for (ServerPlayer player : e.getPlayerList().getPlayers()) send(player);
        });
    }

    private static void send(ServerPlayer player) {
        LegacyNetwork.sendToPlayer(player, new LegacyPayload(FAMILY, "", 0, write(BuiltAdvancements1122.displays())));
    }

    /** The displays as 1.12 wrote them: a count, then for each the id and the display's own write. */
    public static byte[] write(Map<String, DisplayInfo> displays) {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        Map<String, byte[]> written = new LinkedHashMap<>();
        for (var e : displays.entrySet()) {
            try {
                PacketBuffer one = new PacketBuffer(Unpooled.buffer());
                e.getValue().write(one);
                byte[] bytes = new byte[one.readableBytes()];
                one.readBytes(bytes);
                written.put(e.getKey(), bytes);
            } catch (RuntimeException | LinkageError failure) {
                LOG.warn("Cannot send the display of the advancement {}: {}", e.getKey(), failure.toString());
            }
        }
        buf.writeVarInt(written.size());
        for (var e : written.entrySet()) {
            buf.writeString(e.getKey());
            buf.writeByteArray(e.getValue());
        }
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        return out;
    }

    /** {@link #write}'s form read back, each display through the coremod hook. */
    public static Map<String, DisplayInfo> read(byte[] data) {
        Map<String, DisplayInfo> out = new LinkedHashMap<>();
        PacketBuffer buf = new PacketBuffer(Unpooled.wrappedBuffer(data));
        int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            String id = buf.readString(32767);
            PacketBuffer one = new PacketBuffer(Unpooled.wrappedBuffer(buf.readByteArray()));
            try {
                Object[] a = CoremodSitesGame1122b.DISPLAY_READ.active() ? CoremodSitesGame1122b.DISPLAY_READ.answer(one) : null;
                DisplayInfo display = a != null && a[0] instanceof DisplayInfo d ? d : DisplayInfo.read(one);
                out.put(id, display);
            } catch (java.io.IOException | RuntimeException | LinkageError failure) {
                LOG.warn("Cannot read the display of the advancement {}: {}", id, failure.toString());
            }
        }
        return out;
    }
}

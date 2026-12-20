package dev.modding.legacyconnector.core.scripts;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.network.PacketDistributor;
import dev.modding.legacyconnector.core.network.LegacyPayload;

/**
 * Tooltip changes of legacy scripts ({@code addTooltip}, {@code addShiftTooltip}, {@code removeTooltip}, {@code clearTooltip}). The scripts
 * run on the server, the tooltip is drawn by the client: the server sends the table to each player whenever data packs sync (join and
 * {@code /reload}), on the layer's own payload (family {@link #FAMILY}); {@code client/ScriptTooltipsClient} applies it in the item
 * tooltip event. Each entry names the stacks it is for as an ingredient JSON (the item, its data tag), so a tooltip on a stack with a tag
 * shows on stacks with that tag only, as in CraftTweaker.
 */
public final class ScriptTooltips {
    public static final String FAMILY = "scripts";
    public static final String CHANNEL = "tooltips";

    /** {@code kind}: addTooltip, addShiftTooltip, removeTooltip (text = regex), clearTooltip (info "leaveName" keeps the name). */
    public record Entry(String ingredient, String kind, String text, String info) {}

    private static volatile List<Entry> entries = List.of();
    private static volatile boolean everSet;

    private ScriptTooltips() {}

    /** Replaces the table (each server script run sets it anew); players get it at the next data pack sync. */
    public static void set(List<Entry> list) {
        entries = List.copyOf(list);
        everSet = true;
    }

    public static List<Entry> entries() {
        return entries;
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (!everSet) return;
        LegacyPayload payload = new LegacyPayload(FAMILY, CHANNEL, 0, encode(entries));
        if (event.getPlayer() != null) send(event.getPlayer(), payload);
        else event.getPlayerList().getPlayers().forEach(player -> send(player, payload));
    }

    private static void send(ServerPlayer player, LegacyPayload payload) {
        if (player.connection != null) dev.modding.legacyconnector.core.network.LegacyNetwork.sendToPlayer(player, payload);
    }

    public static byte[] encode(List<Entry> list) {
        JsonArray arr = new JsonArray();
        for (Entry e : list) {
            JsonObject o = new JsonObject();
            o.add("ingredient", JsonParser.parseString(e.ingredient()));
            o.addProperty("kind", e.kind());
            if (e.text() != null) o.addProperty("text", e.text());
            if (e.info() != null) o.addProperty("info", e.info());
            arr.add(o);
        }
        return arr.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static List<Entry> decode(byte[] data) {
        List<Entry> out = new ArrayList<>();
        for (var el : JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonArray()) {
            JsonObject o = el.getAsJsonObject();
            out.add(new Entry(o.get("ingredient").toString(), o.get("kind").getAsString(), o.has("text") ? o.get("text").getAsString() : null,
                    o.has("info") ? o.get("info").getAsString() : null));
        }
        return out;
    }
}

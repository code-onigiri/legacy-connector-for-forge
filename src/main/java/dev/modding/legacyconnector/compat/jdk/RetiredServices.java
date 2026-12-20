package dev.modding.legacyconnector.compat.jdk;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Web services legacy mods ask that have shut down, answered from the service that has the same data today, in the format of the old one.
 * Chosen by address ({@link NetCompat} sees every connection a translated mod opens); when the new service does not answer, the mod gets the
 * {@link IOException} a failed download always was and uses its own fallback.
 *
 * <p>eddb.io, the Elite Dangerous trade database, has closed: its commodity list ({@code archive/v6/commodities.json}) is built from the
 * current market averages of the Ardent API.
 */
final class RetiredServices {
    private static final String COMMODITIES = "https://api.ardent-insight.com/v2/commodities";
    /** The old list's names of commodities whose name today is not the game's identifier with a capital letter. */
    private static final Map<String, String> NAMES = Map.of(
            "metaalloys", "Meta-Alloys",
            "unknownartifact", "Thargoid Sensor",
            "unknownartifact2", "Thargoid Probe",
            "unknownartifact3", "Thargoid Link");

    private RetiredServices() {}

    /** The connection that answers for a retired address, or null for every other address. */
    static URLConnection open(URL url) {
        String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.ROOT);
        if ((host.equals("eddb.io") || host.equals("www.eddb.io")) && url.getPath().endsWith("/commodities.json")) return new Commodities(url);
        return null;
    }

    private static final class Commodities extends URLConnection {
        private byte[] answer;

        Commodities(URL url) {
            super(url);
        }

        @Override
        public void connect() throws IOException {
            if (answer != null) return;
            URLConnection now = NetCompat.openConnection(URI.create(COMMODITIES).toURL());
            if (getConnectTimeout() > 0) now.setConnectTimeout(getConnectTimeout());
            now.setRequestProperty("Accept", "application/json");
            try (InputStreamReader in = new InputStreamReader(now.getInputStream(), StandardCharsets.UTF_8)) {
                answer = commodities(JsonParser.parseReader(in)).toString().getBytes(StandardCharsets.UTF_8);
            } catch (RuntimeException e) {
                throw new IOException("The commodity list could not be read", e);
            }
            connected = true;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            connect();
            return new ByteArrayInputStream(answer);
        }

        @Override
        public String getContentType() {
            return "application/json";
        }
    }

    /**
     * The old list ({@code name}, {@code average_price}, {@code min/max_sell_price}, {@code min/max_buy_price}) from today's. The average is the
     * one stations pay, as it was. A commodity no station trades is left out and a price nobody quotes has no key: readers take a missing one
     * for "use the average", a null one broke them.
     */
    static JsonArray commodities(JsonElement today) {
        JsonArray out = new JsonArray();
        for (JsonElement element : today.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject from = element.getAsJsonObject();
            JsonElement average = price(from, "avgSellPrice");
            if (average == null) average = price(from, "avgBuyPrice");
            if (average == null || !from.has("commodityName")) continue;
            String id = from.get("commodityName").getAsString();
            if (id.isEmpty()) continue;
            JsonObject to = new JsonObject();
            to.addProperty("name", NAMES.getOrDefault(id, Character.toUpperCase(id.charAt(0)) + id.substring(1)));
            to.add("average_price", average);
            copy(from, "minSellPrice", to, "min_sell_price");
            copy(from, "maxSellPrice", to, "max_sell_price");
            copy(from, "minBuyPrice", to, "min_buy_price");
            copy(from, "maxBuyPrice", to, "max_buy_price");
            out.add(to);
        }
        return out;
    }

    private static void copy(JsonObject from, String key, JsonObject to, String name) {
        JsonElement value = price(from, key);
        if (value != null) to.add(name, value);
    }

    private static JsonElement price(JsonObject from, String key) {
        JsonElement value = from.get(key);
        return value == null || !value.isJsonPrimitive() || value.getAsInt() <= 0 ? null : value;
    }
}

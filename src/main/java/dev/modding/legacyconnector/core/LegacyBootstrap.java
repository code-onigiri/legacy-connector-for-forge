package dev.modding.legacyconnector.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Called from the {@code @Mod} entrypoint class that the loader generates into every translated jar.
 *
 * <p>FML constructs mods in parallel, which legacy mods were never written for (1.7.10 FML was strictly
 * sequential). So this only records the mod; {@link LegacyLifecycle} instantiates legacy mod classes later,
 * one by one in dependency order, on the main thread.</p>
 */
public final class LegacyBootstrap {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    private LegacyBootstrap() {}

    private static final java.util.Map<String, String> INJECTED = injectedDependencies();

    /** FML's pack-supplied ordering constraints supplement @Mod without changing the jar. */
    private static java.util.Map<String, String> injectedDependencies() {
        Path file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("injectedDependencies.json");
        if (!Files.isRegularFile(file)) return java.util.Map.of();
        var result = new java.util.HashMap<String, String>();
        try (var reader = Files.newBufferedReader(file)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var mod = entry.getAsJsonObject();
                String id = mod.get("modId").getAsString();
                for (var dep : mod.getAsJsonArray("deps")) {
                    var rule = dep.getAsJsonObject();
                    String type = rule.get("type").getAsString();
                    String target = rule.get("target").getAsString();
                    if (!(type.equals("before") || type.equals("after")) || target.isBlank() || target.contains(";"))
                        throw new IllegalArgumentException("Invalid dependency for " + id + ": " + rule);
                    result.merge(id, ";" + type + ":" + target, String::concat);
                }
            }
            return result;
        } catch (java.io.IOException | RuntimeException e) {
            LOG.error("Skipping invalid injected dependencies in {}", file, e);
            return java.util.Map.of();
        }
    }

    public static void construct(String version, String legacyId, String mainClass, IEventBus modBus, ModContainer container) {
        JsonObject meta = readMetadata(container, legacyId);
        LegacyModRecord record = new LegacyModRecord(version, legacyId, mainClass, container, modBus, meta);
        if (meta != null && LegacyMods.family(version).equals("1.7.10") && INJECTED.containsKey(legacyId))
            meta.addProperty("dependencies", record.dependencies() + INJECTED.get(legacyId));
        // Forge's vanilla milk bucket only exposes fluid if requested before the registry events.
        if (LegacyMods.family(version).equals("1.7.10")) net.minecraftforge.common.ForgeMod.enableMilkFluid();
        LegacyMods.add(record);
        LOG.info("Discovered legacy {} mod {} ({}) as {}", record.displayVersion(), legacyId, mainClass, record.modernId);
    }

    private static JsonObject readMetadata(ModContainer container, String legacyId) {
        try {
            Path path = container.getModInfo().getOwningFile().getFile().findResource("META-INF", "legacyconnector", "legacy-mods.json");
            if (!Files.exists(path)) return null;
            try (InputStream in = Files.newInputStream(path)) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement e : root.getAsJsonArray("mods")) {
                    if (e.getAsJsonObject().get("legacyId").getAsString().equals(legacyId)) return e.getAsJsonObject();
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read legacy metadata for {}", legacyId, e);
        }
        return null;
    }
}

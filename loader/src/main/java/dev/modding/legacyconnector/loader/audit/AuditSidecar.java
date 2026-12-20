package dev.modding.legacyconnector.loader.audit;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.shim.ShimIndex;

/**
 * The cached audit of one translated jar, next to the translation cache entry ({@code <name>.audit.json}): {@code {livenessDigest, jar, mc, text, audit}}.
 * Valid as long as the liveness index it was made from is the running build's; otherwise it is made again from the cached translated jar
 * (a second or less), so a rebuilt layer never shows an old audit.
 */
public final class AuditSidecar {
    public static final int TOP = 5;
    private static final AuditAllowlist ALLOWLIST = AuditAllowlist.load();

    public record Loaded(String text, JsonObject audit, JsonObject whole) {}

    private AuditSidecar() {}

    /** The audit of {@code translated}, from {@code sidecar} when current, else computed and written. Null when the audit is unavailable. */
    public static Loaded ensure(Path translated, Path sidecar, LegacyJar jar, ShimIndex index, LivenessSource source) {
        if (!source.available() || !Files.isRegularFile(translated)) return null;
        try {
            if (Files.isRegularFile(sidecar)) {
                JsonObject o = new Gson().fromJson(Files.readString(sidecar, StandardCharsets.UTF_8), JsonObject.class);
                if (o != null && source.digest().equals(o.has("livenessDigest") ? o.get("livenessDigest").getAsString() : "")) {
                    return new Loaded(o.get("text").getAsString(), o.getAsJsonObject("audit"), o);
                }
            }
            TranslationAudit.Result r = TranslationAudit.run(translated, jar.version, index, source.get(), ALLOWLIST);
            JsonObject o = new JsonObject();
            o.addProperty("livenessDigest", source.digest());
            o.addProperty("jar", jar.fileName());
            o.addProperty("mc", jar.version.id());
            String text = r.text(TOP, "  ");
            o.addProperty("text", text);
            o.add("audit", r.json());
            Files.writeString(sidecar, new Gson().toJson(o), StandardCharsets.UTF_8);
            return new Loaded(text, r.json(), o);
        } catch (IOException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}

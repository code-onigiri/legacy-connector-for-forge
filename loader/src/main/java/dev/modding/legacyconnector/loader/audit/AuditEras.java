package dev.modding.legacyconnector.loader.audit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Era rules: methods the layer calls (so they are "live") that the original game of some legacy versions never called. A mod of such a version
 * that overrides one gets behaviour its own game never had. Resource {@code legacyconnector/audit-eras.tsv}:
 * {@code member pattern (* wildcard) <TAB> version ids (comma) the original game did not call it for <TAB> reason}. The opposite direction (a method
 * only old mods call) needs no rule: the layer's own calls decide, and the forward layers (1.6.4 and older) run on the same bridges.
 */
public final class AuditEras {
    public static final String RESOURCE = "/legacyconnector/audit-eras.tsv";

    private record Entry(Pattern member, Set<String> versions, String reason) {}

    private final List<Entry> entries = new ArrayList<>();

    public static AuditEras load() {
        try (InputStream in = AuditEras.class.getResourceAsStream(RESOURCE)) {
            return in == null ? new AuditEras() : read(in);
        } catch (IOException e) {
            return new AuditEras();
        }
    }

    public static AuditEras read(InputStream in) throws IOException {
        AuditEras a = new AuditEras();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\t", 3);
                if (p.length < 3 || p[2].isBlank()) throw new IOException("audit eras line " + n + ": pattern, versions and a reason are required");
                String re = Arrays.stream(p[0].split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"));
                a.entries.add(new Entry(Pattern.compile(re), Set.of(p[1].split(",")), p[2]));
            }
        }
        return a;
    }

    /** True when the original game of {@code versionId} never called the method (display form). */
    public boolean uncalledIn(String versionId, String member) {
        for (Entry e : entries) if (e.versions.contains(versionId) && e.member.matcher(member).matches()) return true;
        return false;
    }
}

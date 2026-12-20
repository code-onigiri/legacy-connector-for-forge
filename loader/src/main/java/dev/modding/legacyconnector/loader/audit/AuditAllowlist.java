package dev.modding.legacyconnector.loader.audit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Findings that are expected, with the reason. Resource {@code legacyconnector/audit-allowlist.tsv}, one entry per line:
 * {@code kind <TAB> member pattern (* matches anything) <TAB> reason}; {@code #} starts a comment. A line without a reason is rejected, so every
 * exemption stays explained. Members are the display form of {@link TranslationAudit#display}.
 */
public final class AuditAllowlist {
    public static final String RESOURCE = "/legacyconnector/audit-allowlist.tsv";

    private record Entry(String kind, Pattern member, String reason) {}

    private final List<Entry> entries = new ArrayList<>();

    public static AuditAllowlist load() {
        try (InputStream in = AuditAllowlist.class.getResourceAsStream(RESOURCE)) {
            return in == null ? new AuditAllowlist() : read(in);
        } catch (IOException e) {
            return new AuditAllowlist();
        }
    }

    public static AuditAllowlist read(InputStream in) throws IOException {
        AuditAllowlist a = new AuditAllowlist();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\t", 3);
                if (p.length < 3 || p[2].isBlank()) throw new IOException("audit allowlist line " + n + ": kind, pattern and a reason are required");
                String re = java.util.Arrays.stream(p[1].split("\\*", -1)).map(Pattern::quote).collect(java.util.stream.Collectors.joining(".*"));
                a.entries.add(new Entry(p[0], Pattern.compile(re), p[2]));
            }
        }
        return a;
    }

    public int size() {
        return entries.size();
    }

    /** True when the finding is allowlisted. */
    public boolean allows(String kind, String member) {
        for (Entry e : entries) if (e.kind.equals(kind) && e.member.matcher(member).matches()) return true;
        return false;
    }

    /** Removes the allowlisted findings of a result. */
    public void apply(TranslationAudit.Result r) {
        if (entries.isEmpty()) return;
        for (var kindEntry : new ArrayList<>(r.findings.entrySet())) {
            Map<String, TranslationAudit.Agg> m = kindEntry.getValue();
            m.entrySet().removeIf(e -> {
                boolean drop = allows(kindEntry.getKey(), e.getKey().replaceFirst("  \\[.*$", ""));
                if (drop) r.allowed += e.getValue().sites;
                return drop;
            });
            if (m.isEmpty()) r.findings.remove(kindEntry.getKey());
        }
    }
}

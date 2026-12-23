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

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Legacy Connector");

    /**
     * The shipped allowlist. A malformed line is skipped with a warning naming it; the other entries still apply (one bad line used to turn
     * the whole list into an empty one without a word, and every allowlisted finding back into noise).
     */
    public static AuditAllowlist load() {
        try (InputStream in = AuditAllowlist.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                LOG.warn("Audit allowlist {} not found; no finding is allowlisted", RESOURCE);
                return new AuditAllowlist();
            }
            return read(in, problem -> LOG.warn("Audit allowlist {}: {}; the line is skipped", RESOURCE, problem));
        } catch (IOException e) {
            LOG.warn("Audit allowlist {} could not be read; no finding is allowlisted: {}", RESOURCE, e.toString());
            return new AuditAllowlist();
        }
    }

    /** Strict form (tests, tools): a malformed line is an error. */
    public static AuditAllowlist read(InputStream in) throws IOException {
        List<String> problems = new ArrayList<>();
        AuditAllowlist a = read(in, problems::add);
        if (!problems.isEmpty()) throw new IOException("audit allowlist " + problems.get(0));
        return a;
    }

    /** Reads the entries; a malformed line is handed to {@code problem} (with its number) and skipped. */
    public static AuditAllowlist read(InputStream in, java.util.function.Consumer<String> problem) throws IOException {
        AuditAllowlist a = new AuditAllowlist();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.split("\t", 3);
                if (p.length < 3 || p[0].isBlank() || p[1].isBlank() || p[2].isBlank()) {
                    problem.accept("line " + n + ": kind, pattern and a reason are required (" + line.strip() + ")");
                    continue;
                }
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

package dev.modding.legacyconnector.core.report;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The bug report bundle behind {@code /legacyconnector report}: a zip of the logs and the Legacy Connector reports with the user's home
 * directory, user name and session tokens removed. No Minecraft types here, so it is unit-testable; {@link BugReport} gathers the
 * game-side facts (summary text, file locations).
 */
public final class BugReportBundle {
    /** Largest size of a text file kept whole; a bigger file keeps its head and its tail with a marker between. */
    public static final long DEFAULT_CAP = 8L * 1024 * 1024;

    private BugReportBundle() {}

    // ------------------------------------------------------------------ redaction

    private static final String BAD = "[^\\\\/\\s\"'<>|:*?]+";
    private static final Pattern WIN_USER = Pattern.compile("(?i)[A-Za-z]:(?:\\\\+|/+)Users(?:\\\\+|/+)" + BAD);
    private static final Pattern MAC_USER = Pattern.compile("/Users/" + BAD);
    private static final Pattern LINUX_USER = Pattern.compile("/home/" + BAD);
    private static final Pattern LAUNCH_ARG = Pattern.compile(
            "(?i)(--(?:accessToken|session|sessionId|uuid|xuid|clientId|userProperties|profileProperties)[ =]+)\\S+");
    private static final Pattern TOKEN_FIELD = Pattern.compile(
            "(?i)((?:access[_-]?token|session[_-]?id|session[_-]?token|auth[_-]?token|refresh[_-]?token|client[_-]?secret)[\"']?\\s*[:=]\\s*[\"']?)[A-Za-z0-9._~+/=:-]{8,}");
    private static final Pattern SESSION_TOKEN = Pattern.compile("(?i)token:[A-Za-z0-9._-]{16,}(?::[0-9a-f-]{8,})?");
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{16,}");
    private static final Pattern SETTING_USER = Pattern.compile("(?i)(Setting user:\\s*)\\S+");

    private static final String IPV4 = "(?!127\\.|0\\.0\\.0\\.0)\\d{1,3}(?:\\.\\d{1,3}){3}";
    /** An address with a port, or behind the slash Java prints before one; a bare four-part number is a mod version more often than an address. */
    private static final Pattern ADDRESS = Pattern.compile("(?<![\\d.])" + IPV4 + "(?=:\\d{2,5}(?!\\d))|(?<=[\\[\\s(]/)" + IPV4 + "(?![\\d.])"
            + "|\\[(?=[0-9A-Fa-f:]*:[0-9A-Fa-f:]*:)(?!::1?\\]|0:0:0:0:0:0:0:[01]\\])[0-9A-Fa-f:.]+(?:%\\w+)?\\](?=:\\d{2,5}(?!\\d))");
    private static final Pattern CONNECTING = Pattern.compile("(?i)(Connecting to )[^\\s,]+(?=, ?\\d+)");
    private static final Pattern UNKNOWN_HOST = Pattern.compile("(UnknownHostException: )[^\\s:]+");
    private static final Pattern SERVER_ARG = Pattern.compile("(?i)(--(?:server|quickPlayMultiplayer)[ =]+)\\S+");

    /** Launch options that say something about a problem and hold no data of the user: memory, collector, module access, and the game's own switches. */
    private static final Pattern JVM_ARGUMENT = Pattern.compile("-X(?:m[nsx]|ss|int|comp|share).*|-XX:(?![A-Za-z]*(?:Path|File|Command|Error)\\b).*"
            + "|--(?:add-opens|add-exports|add-modules|add-reads|enable-native-access|enable-preview).*"
            + "|-D(?:legacyconnector|fml|neoforge|mixin|java\\.net\\.preferIPv[46]\\w*|file\\.encoding|user\\.language|sun\\.java2d|org\\.lwjgl|log4j2)[.=\\w].*"
            + "|-D(?:file\\.encoding|user\\.language)=.*");

    /** The launch options of the allow-list; the others are only counted. */
    public static String jvmArguments(List<String> arguments) {
        List<String> kept = new ArrayList<>();
        for (String a : arguments) if (JVM_ARGUMENT.matcher(a).matches()) kept.add(a);
        int left = arguments.size() - kept.size();
        return String.join(" ", kept) + (left == 0 ? "" : (kept.isEmpty() ? "" : " ") + "(" + left + " more not shown)");
    }

    /** Removes personal data from log and report text. */
    public static final class Redactor {
        private final List<String> homes = new ArrayList<>();
        private final Pattern userPattern;

        /** @param homes home directories to replace literally (any slash style); @param user the OS user name, or null */
        public Redactor(List<String> homes, String user) {
            Set<String> seen = new LinkedHashSet<>();
            for (String h : homes) {
                if (h == null || h.isBlank() || h.length() < 4) continue;
                String t = h.trim();
                seen.add(t);
                seen.add(t.replace('\\', '/'));
                seen.add(t.replace('/', '\\'));
                seen.add(t.replace("\\", "\\\\"));
            }
            this.homes.addAll(seen);
            this.homes.sort((a, b) -> b.length() - a.length());
            this.userPattern = user == null || user.length() < 3 ? null
                    : Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(user) + "(?![A-Za-z0-9_])");
        }

        public String redact(String text) {
            String s = text;
            for (String h : homes) s = s.replace(h, "<home>");
            s = WIN_USER.matcher(s).replaceAll("<home>");
            s = MAC_USER.matcher(s).replaceAll("<home>");
            s = LINUX_USER.matcher(s).replaceAll("<home>");
            if (userPattern != null) s = userPattern.matcher(s).replaceAll("<user>");
            s = LAUNCH_ARG.matcher(s).replaceAll("$1<redacted>");
            s = TOKEN_FIELD.matcher(s).replaceAll("$1<redacted>");
            s = SESSION_TOKEN.matcher(s).replaceAll("token:<redacted>");
            s = BEARER.matcher(s).replaceAll("$1<redacted>");
            s = SERVER_ARG.matcher(s).replaceAll("$1<server>");
            s = CONNECTING.matcher(s).replaceAll("$1<server>");
            s = UNKNOWN_HOST.matcher(s).replaceAll("$1<server>");
            s = ADDRESS.matcher(s).replaceAll("<address>");
            s = SETTING_USER.matcher(s).replaceAll("$1<player>");
            return s;
        }

        /** The default redactor: this machine's home directory and user name. */
        public static Redactor ofSystem() {
            return new Redactor(List.of(System.getProperty("user.home", ""), System.getenv().getOrDefault("USERPROFILE", ""),
                    System.getenv().getOrDefault("HOME", "")), System.getProperty("user.name"));
        }
    }

    // ------------------------------------------------------------------ size cap

    /** The file's text, or its first and last {@code cap/2} bytes with a marker line when it is larger than {@code cap}. */
    public static String readCapped(Path file, long cap) throws IOException {
        long size = Files.size(file);
        if (size <= cap) return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        long half = Math.max(1, cap / 2);
        byte[] head = new byte[(int) half];
        byte[] tail = new byte[(int) half];
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            f.readFully(head);
            f.seek(size - half);
            f.readFully(tail);
        }
        long cut = size - 2 * half;
        String nl = System.lineSeparator();
        return new String(head, StandardCharsets.UTF_8) + nl + "... [Legacy Connector bundle: " + cut
                + " bytes omitted from the middle of this " + size + " byte file] ..." + nl
                + new String(tail, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ zip

    /**
     * Writes {@code <outDir>/legacyconnector-bundle-<stamp>.zip} with {@code summary.txt} and each existing file (entry name = file name),
     * every text capped and redacted.
     *
     * @return the zip path
     */
    public static Path write(Path outDir, String stamp, String summary, List<Path> files, Redactor redactor, long cap) throws IOException {
        Files.createDirectories(outDir);
        Path zip = outDir.resolve("legacyconnector-bundle-" + stamp + ".zip");
        Set<String> names = new LinkedHashSet<>();
        try (OutputStream os = Files.newOutputStream(zip); ZipOutputStream out = new ZipOutputStream(os, StandardCharsets.UTF_8)) {
            put(out, "summary.txt", redactor.redact(summary));
            names.add("summary.txt");
            for (Path f : files) {
                if (f == null || !Files.isRegularFile(f)) continue;
                String name = f.getFileName().toString();
                if (!names.add(name)) continue;
                String text;
                try {
                    text = readCapped(f, cap);
                } catch (IOException e) {
                    text = "Could not read " + name + ": " + e;
                }
                put(out, name, redactor.redact(text));
            }
        }
        return zip;
    }

    private static void put(ZipOutputStream out, String name, String text) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }
}

package dev.modding.legacyconnector.core.worldgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What {@link TerrainLaneCheck} found, kept over sessions: one small file per dimension and world, valid only for the exact key
 * ({@link TerrainLaneKey}) it was written with. A wrong "yes" is wrong terrain, so everything that is not a complete file of this format with
 * this key counts as no answer.
 */
public final class TerrainLaneAnswers {
    /** After this many sessions whose checks all said yes, the answer is used without checking again. */
    public static final int ENOUGH = 3;
    private static final String HEADER = "legacyconnector terrain lanes 1";
    private static final Pattern ANSWER = Pattern.compile("no|yes ([1-9])");

    /** @param yes several instances may build at once; @param sessions how many sessions' checks said so (0 for no) */
    public record Answer(boolean yes, int sessions) {
        public boolean settled() {
            return !yes || sessions >= ENOUGH;
        }
    }

    private final Path file;

    /** @param slot what the file is for (world and dimension); a changed key replaces the slot's file instead of adding one */
    public TerrainLaneAnswers(Path folder, String slot) {
        file = folder.resolve(new TerrainLaneKey().add("slot", slot).hex().substring(0, 24) + ".txt");
    }

    /** The answer kept for this key, or null: none, another key, damaged, or {@code key} null. */
    public Answer read(String key) {
        if (key == null) return null;
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 1024) return null;
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.size() != 4 || !lines.get(0).equals(HEADER) || !lines.get(1).equals(key)) return null;
            Matcher m = ANSWER.matcher(lines.get(2));
            if (!m.matches() || !lines.get(3).equals(seal(key, lines.get(2)))) return null;
            return m.group(1) == null ? new Answer(false, 0) : new Answer(true, Integer.parseInt(m.group(1)));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Keeps an answer (whole file or none); nothing without a key. */
    public void write(String key, Answer answer) throws IOException {
        if (key == null) return;
        String text = answer.yes() ? "yes " + Math.max(1, Math.min(answer.sessions(), ENOUGH)) : "no";
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "answer", ".tmp");
        try {
            Files.write(tmp, List.of(HEADER, key, text, seal(key, text)), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Forgets the answer. */
    public void forget() throws IOException {
        Files.deleteIfExists(file);
    }

    public Path file() {
        return file;
    }

    private static String seal(String key, String answer) {
        return new TerrainLaneKey().add(HEADER, key).add("answer", answer).hex();
    }
}

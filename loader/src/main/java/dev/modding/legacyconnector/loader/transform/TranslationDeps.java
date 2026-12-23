package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import dev.modding.legacyconnector.loader.shim.ClassInfo;

/**
 * What one jar's translation asked about the rest of the mod set, and the answers it got: the dependency file of a cached translation (as
 * a build tool keeps the headers a compile read). A later launch reuses the translation when every recorded question still gets the same
 * answer, so adding or removing a mod re-translates only the jars that looked at it, not every jar of the set.
 *
 * <p>Questions are recorded on the translating thread (a jar is translated on one thread; {@link #during} binds the recorder). Kinds:
 * {@code peer} (a class of another legacy jar of the set, answered by the stamps of the jars that hold it), {@code native-info},
 * {@code native-declared}, {@code native-calls}, {@code native-presence}, {@code native-nowhere}, {@code native-overwrites}, {@code native-libpkg} (the native 1.21.1 mods, {@link NativeClasses1201}), {@code fallback} (the 1.20.1 library
 * fallback roots, {@link Mc1201Tables}). A translation that reads a whole set (iterates the peer classes) cannot list its questions: it is
 * marked {@link #whole} and is valid only for the same full mod-set digest, as before.
 */
public final class TranslationDeps {
    private static final ThreadLocal<TranslationDeps> CURRENT = new ThreadLocal<>();
    static final String HEADER = "legacyconnector translation deps 1";

    /** Answers the questions of a dependency file for the current launch (the locator's view of the mod set). */
    public interface Answers {
        /** The answer for (kind, question) now, or null when the kind is unknown (the file is then not trusted). */
        String answer(String kind, String question);
    }

    private final ConcurrentHashMap<String, String> answers = new ConcurrentHashMap<>();
    private final Answers peers;
    private volatile String whole;

    /** @param peerAnswers answers {@code peer} questions (the class names of the other legacy jars) */
    public TranslationDeps(Answers peerAnswers) {
        this.peers = peerAnswers;
    }

    /** Runs the translation with this recorder bound to the thread. */
    public <T> T during(Callable<T> work) throws Exception {
        TranslationDeps before = CURRENT.get();
        CURRENT.set(this);
        try {
            return work.call();
        } finally {
            if (before == null) CURRENT.remove();
            else CURRENT.set(before);
        }
    }

    /** True while a translation with a recorder runs on this thread (callers skip building an answer otherwise). */
    public static boolean active() {
        return CURRENT.get() != null;
    }

    /** Records a question and its answer (the first answer of a question is kept; the answer is built only for a new question). */
    public static void record(String kind, String question, Supplier<String> answer) {
        TranslationDeps d = CURRENT.get();
        if (d == null) return;
        d.answers.computeIfAbsent(kind + "\t" + question, k -> clean(answer.get()));
    }

    /** The translation read a whole set: its questions cannot be listed. */
    public static void readWhole(String what) {
        TranslationDeps d = CURRENT.get();
        if (d != null && d.whole == null) d.whole = what;
    }

    public boolean whole() {
        return whole != null;
    }

    /** The peer map the translation gets: every lookup is a recorded question; iterating it marks the translation {@link #whole}. */
    public Map<String, ClassInfo> peers(Map<String, ClassInfo> all) {
        return new RecordingPeers(all, this);
    }

    private static String clean(String s) {
        return s == null ? "-" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    /** Writes the dependency file: the questions and answers, or, for a whole-set translation, the full mod-set digest it is valid for. */
    public void write(Path file, byte[] fullSet) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        if (whole != null) {
            lines.add("whole\t" + (fullSet == null ? "-" : HexFormat.of().formatHex(fullSet)) + "\t" + clean(whole));
        } else {
            for (var e : new TreeMap<>(answers).entrySet()) lines.add(e.getKey() + "\t" + e.getValue());
        }
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }

    /**
     * Whether a cached translation's dependency file holds for this launch: every question gets the recorded answer (or, for a whole-set
     * translation, the full mod-set digest is the same). A missing or unreadable file never holds.
     */
    public static boolean holds(Path file, Answers now, byte[] fullSet) {
        return mismatch(file, now, fullSet) == null;
    }

    /** The first question whose answer changed (for the log), {@code "(no dependency file)"}, or null when the file holds. */
    public static String mismatch(Path file, Answers now, byte[] fullSet) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return "(no dependency file)";
        }
        if (lines.isEmpty() || !HEADER.equals(lines.get(0))) return "(no dependency file)";
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isEmpty()) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) return "(unreadable line " + i + ")";
            if (f[0].equals("whole")) {
                String want = fullSet == null ? "-" : HexFormat.of().formatHex(fullSet);
                if (!want.equals(f[1])) return "the mod set (" + (f.length > 2 ? f[2] : "whole set read") + ")";
                continue;
            }
            if (f.length < 3) return "(unreadable line " + i + ")";
            String got;
            try {
                got = clean(now.answer(f[0], f[1]));
            } catch (RuntimeException e) {
                return f[0] + " " + f[1] + " (" + e + ")";
            }
            if (got == null || !got.equals(f[2])) return f[0] + " " + f[1];
        }
        return null;
    }

    /** {@code peer} answers of the jar being translated (the questions this recorder asks the locator's index). */
    String peerAnswer(String name) {
        return peers == null ? null : peers.answer("peer", name);
    }

    /**
     * The peer classes as the translation sees them. {@code get}, {@code containsKey} and {@code keySet().contains} are questions; anything
     * that walks the set (entrySet, values, keySet iteration, size) reads it whole.
     */
    private static final class RecordingPeers extends AbstractMap<String, ClassInfo> {
        private final Map<String, ClassInfo> all;
        private final TranslationDeps deps;

        RecordingPeers(Map<String, ClassInfo> all, TranslationDeps deps) {
            this.all = all;
            this.deps = deps;
        }

        private void asked(Object key) {
            if (key instanceof String name && deps.whole == null) deps.answers.computeIfAbsent("peer\t" + name, k -> clean(deps.peerAnswer(name)));
        }

        @Override
        public ClassInfo get(Object key) {
            asked(key);
            return all.get(key);
        }

        @Override
        public boolean containsKey(Object key) {
            asked(key);
            return all.containsKey(key);
        }

        @Override
        public ClassInfo getOrDefault(Object key, ClassInfo fallback) {
            asked(key);
            return all.getOrDefault(key, fallback);
        }

        @Override
        public int size() {
            deps.whole = deps.whole == null ? "peer classes counted" : deps.whole;
            return all.size();
        }

        @Override
        public boolean isEmpty() {
            // an empty set and a non-empty one translate alike only if nothing is looked up; a translation asks by name, so this is a whole read
            deps.whole = deps.whole == null ? "peer classes counted" : deps.whole;
            return all.isEmpty();
        }

        @Override
        public Collection<ClassInfo> values() {
            deps.whole = deps.whole == null ? "peer classes iterated" : deps.whole;
            return all.values();
        }

        @Override
        public void forEach(BiConsumer<? super String, ? super ClassInfo> action) {
            deps.whole = deps.whole == null ? "peer classes iterated" : deps.whole;
            all.forEach(action);
        }

        @Override
        public Set<Entry<String, ClassInfo>> entrySet() {
            deps.whole = deps.whole == null ? "peer classes iterated" : deps.whole;
            return all.entrySet();
        }

        @Override
        public Set<String> keySet() {
            return new AbstractSet<>() {
                @Override
                public boolean contains(Object o) {
                    asked(o);
                    return all.containsKey(o);
                }

                @Override
                public Iterator<String> iterator() {
                    deps.whole = deps.whole == null ? "peer class names iterated" : deps.whole;
                    return all.keySet().iterator();
                }

                @Override
                public int size() {
                    deps.whole = deps.whole == null ? "peer class names counted" : deps.whole;
                    return all.size();
                }
            };
        }
    }
}

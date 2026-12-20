package dev.modding.legacyconnector.core.report;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Folds the repeating part of a stack trace into one line, so a crash report stays small enough to share. A stack overflow prints its
 * loop up to the JVM's frame limit (about 1000 frames), twice in a report, and in a modded game every frame line also lists the
 * transformers and mixins of its class: one loop made 1.4 MB reports. The trace keeps everything before the loop, the loop twice (so
 * the frames that call each other stay visible), one line saying how many frames were left out, and everything after the loop.
 * Applied to the exception, its causes and its suppressed exceptions. Traces without a loop are left alone.
 */
public final class StackTrim {
    /** Shorter traces are never trimmed. */
    private static final int MIN_FRAMES = 128;
    /** The longest loop looked for, and how far down the trace a loop may start. */
    private static final int MAX_PERIOD = 120;
    private static final int MAX_START = 64;
    /** A loop must repeat this often to be folded. */
    private static final int MIN_REPEATS = 4;

    private StackTrim() {}

    public static void trim(Throwable root) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Throwable> todo = new ArrayList<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            Throwable t = todo.remove(todo.size() - 1);
            if (t == null || !seen.add(t)) continue;
            try {
                StackTraceElement[] folded = fold(t.getStackTrace());
                if (folded != null) t.setStackTrace(folded);
            } catch (RuntimeException e) {
                // a crash report must never fail because of its own extras
            }
            todo.add(t.getCause());
            todo.addAll(Arrays.asList(t.getSuppressed()));
        }
    }

    /** The folded trace, or null when it has no loop worth folding. */
    static StackTraceElement[] fold(StackTraceElement[] frames) {
        if (frames == null || frames.length < MIN_FRAMES) return null;
        for (int start = 0; start < Math.min(MAX_START, frames.length); start++) {
            for (int period = 1; period <= MAX_PERIOD && start + 2 * period <= frames.length; period++) {
                int run = 0; // frames from start on that equal the frame one period further down
                while (start + run + period < frames.length && frames[start + run].equals(frames[start + run + period])) run++;
                if (run < period * (MIN_REPEATS - 1)) continue;
                int loopEnd = start + run + period; // the loop covers [start, loopEnd)
                int keep = start + 2 * period;
                int omitted = loopEnd - keep;
                if (omitted <= period) return null;
                List<StackTraceElement> out = new ArrayList<>(keep + 1 + frames.length - loopEnd);
                out.addAll(Arrays.asList(frames).subList(0, keep));
                out.add(new StackTraceElement("...", omitted + " more frames repeating the " + period + " above (a call loop; folded by Legacy Connector)", null, -1));
                out.addAll(Arrays.asList(frames).subList(loopEnd, frames.length));
                return out.toArray(new StackTraceElement[0]);
            }
        }
        return null;
    }
}

package dev.modding.legacyconnector.compat.jdk;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * {@code Throwable.printStackTrace()} of legacy mods. Many legacy mods catch an error in code that runs every tick and print it (a tile entity's
 * update loop, a render hook), which on a host where the error repeats fills the log with the same trace twenty times a second. A trace prints
 * in full the first three times; after that the same trace (same exception class and the same top frames) prints one line at 10, 100, 1000...
 * repeats, so the log still says it keeps happening and how often.
 */
public final class ThrowableCompat {
    private static final int FULL = 3;
    private static final int FRAMES = 8;
    private static final int MAX_KEYS = 4096;
    private static final ConcurrentHashMap<String, AtomicLong> SEEN = new ConcurrentHashMap<>();

    private ThrowableCompat() {}

    public static void printStackTrace(Throwable t) {
        if (t == null) throw new NullPointerException();
        String key = key(t);
        AtomicLong counter = SEEN.size() < MAX_KEYS ? SEEN.computeIfAbsent(key, k -> new AtomicLong()) : SEEN.get(key);
        if (counter == null) {
            // the table is full of other traces: print, as the mod asked
            t.printStackTrace();
            return;
        }
        long n = counter.incrementAndGet();
        if (n <= FULL) {
            t.printStackTrace();
            if (n == FULL) System.err.println("[Legacy Connector] this stack trace keeps repeating; further copies are counted, not printed");
            return;
        }
        if (isPowerOfTen(n)) System.err.println("[Legacy Connector] repeated " + n + " times: " + t);
    }

    private static boolean isPowerOfTen(long n) {
        while (n >= 10 && n % 10 == 0) n /= 10;
        return n == 1;
    }

    private static String key(Throwable t) {
        StringBuilder sb = new StringBuilder(t.getClass().getName());
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < Math.min(FRAMES, st.length); i++) sb.append('|').append(st[i].getClassName()).append('.').append(st[i].getMethodName()).append(':').append(st[i].getLineNumber());
        Throwable cause = t.getCause();
        if (cause != null && cause != t) sb.append("|cause:").append(cause.getClass().getName());
        return sb.toString();
    }
}

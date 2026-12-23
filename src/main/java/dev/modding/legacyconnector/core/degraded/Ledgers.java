package dev.modding.legacyconnector.core.degraded;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import dev.modding.legacyconnector.core.degraded.Degraded.Category;

/**
 * The calls the layer's own code makes into the diagnostics ledgers (see {@link Degraded}): one place, never throws, nothing allocated on
 * a repeated occurrence of a key.
 *
 * <ul>
 *   <li>{@link #swallowed}: a failure the layer catches and throttles itself (tick, render, event handler, generation write, recipe
 *       conversion): per (mod, site, exception) count and the first stack. The mod is the class loader of the legacy object, or of the
 *       exception's first mod frame.</li>
 *   <li>{@link #sampled} (stub and miss census): called from hot paths where a stack walk per call is too dear. Every call is counted on
 *       the key; the calling mod is read from the stack at the 1st, 2nd, 4th, 8th ... and every 65536th call and the calls since the last
 *       sample are charged to it. Attribution is therefore approximate for keys several mods hit; the total per key is exact.</li>
 *   <li>{@link #count}: plain counters the caller attributes itself (world generation, spawn and render audits).</li>
 * </ul>
 */
public final class Ledgers {
    /** Keys per category the sampler tracks (names looked up and absent can be thousands); the rest counts under {@link #OVERFLOW_KEY}. */
    static final int MAX_SAMPLED_KEYS = 3000;
    public static final String OVERFLOW_KEY = "(more keys, not listed)";

    private static final class Sampler {
        final AtomicLong total = new AtomicLong();
        final AtomicLong charged = new AtomicLong();
        volatile String lastOwner = Degraded.OTHER;
        volatile Supplier<String> message;
    }

    @SuppressWarnings("unchecked")
    private static final ConcurrentHashMap<String, Sampler>[] SAMPLERS = new ConcurrentHashMap[Category.values().length];

    static {
        for (int i = 0; i < SAMPLERS.length; i++) SAMPLERS[i] = new ConcurrentHashMap<>();
    }

    private Ledgers() {}

    // ------------------------------------------------------------------ ledger 1

    /**
     * A failure the layer swallowed. {@code site} says where ("legacy tile entity tick", "item renderer"); {@code legacy} is the legacy
     * object or class involved (names the mod), or null to take the mod from the exception's stack.
     */
    public static void swallowed(String site, Object legacy, Throwable t) {
        try {
            if (t == null) return;
            Class<?> cls = legacy instanceof Class<?> c ? c : legacy == null ? null : legacy.getClass();
            String owner = cls != null ? DegradedOwners.of(cls) : ownerOfThrowable(t);
            StackTraceElement[] st = t.getStackTrace();
            String key = site + (cls == null ? "" : " of " + cls.getName()) + ": " + t.getClass().getName() + (st.length > 0 ? " at " + Degraded.shortFrame(st[0]) : "");
            Degraded.thrown(Category.SWALLOWED, owner, key, t);
        } catch (RuntimeException | LinkageError ignored) {
            // the ledger never breaks the caller
        }
    }

    // ------------------------------------------------------------------ ledger 2

    /** A call that reached a stub or default return: {@code api} names the member (class.member). */
    public static void stub(String api) {
        sampled(Category.STUB_HIT, api, null);
    }

    /** A reflection lookup by name that found nothing ({@code key} = "Class.member"). */
    public static void missReflection(String key) {
        sampled(Category.MISS_REFLECTION, key, null);
    }

    /** A legacy lookup of a class by name that does not exist. */
    public static void missClass(String className) {
        sampled(Category.MISS_CLASS, className, null);
    }

    /** A lookup of an absent registry or ore name; {@code kind} is block, item, entity, sound, fluid, ore... */
    public static void missName(String kind, String name) {
        sampled(Category.MISS_NAME, kind + " " + name, null);
    }

    /** A legacy network message dropped ({@code why}: unknown channel, discriminator, wrong side, handler failed). */
    public static void packetDropped(String why, String channel, String detail) {
        sampled(Category.PACKET_DROPPED, why + " " + dev.modding.legacyconnector.core.network.PeerNames.shown(channel) + (detail == null ? "" : " " + detail), null);
    }

    /** Counts a call under {@code key} and charges it to the calling mod at sample points (see the class comment). */
    public static void sampled(Category category, String key, Supplier<String> message) {
        try {
            if (key == null || !LedgerSwitches.enabled(category.ledger)) return;
            ConcurrentHashMap<String, Sampler> map = SAMPLERS[category.ordinal()];
            Sampler s = map.get(key);
            if (s == null) {
                if (map.size() >= MAX_SAMPLED_KEYS) {
                    key = OVERFLOW_KEY;
                    s = map.computeIfAbsent(key, k -> new Sampler());
                } else {
                    s = map.computeIfAbsent(key, k -> new Sampler());
                }
            }
            long n = s.total.incrementAndGet();
            if ((n & (n - 1)) == 0 || (n & 0xFFFF) == 0) {
                String owner = ownerFromStack();
                s.lastOwner = owner;
                if (message != null && s.message == null) s.message = message;
                long weight = n - s.charged.getAndSet(n);
                Degraded.add(category, owner, key, weight, message != null ? message : () -> "");
            }
        } catch (RuntimeException | LinkageError ignored) {
            // the ledger never breaks the caller
        }
    }

    /** Charges the calls since the last sample point to the mod of that sample (before the files are written). */
    static void flush() {
        for (Category c : Category.values()) {
            for (var e : SAMPLERS[c.ordinal()].entrySet()) {
                Sampler s = e.getValue();
                long n = s.total.get();
                long pending = n - s.charged.get();
                if (pending > 0 && s.charged.compareAndSet(s.charged.get(), n)) {
                    Degraded.add(c, s.lastOwner, e.getKey(), pending, () -> "");
                }
            }
        }
    }

    // ------------------------------------------------------------------ audits

    /** Adds {@code n} to a counter the caller attributes itself ({@code owner} = legacy mod id or generator class). */
    public static void count(Category category, String owner, String key, long n) {
        Degraded.add(category, owner, key, n, () -> "");
    }

    /** As {@link #count} with a message kept for the first occurrence. */
    public static void count(Category category, String owner, String key, long n, Supplier<String> message) {
        Degraded.add(category, owner, key, n, message);
    }

    // ------------------------------------------------------------------ owners

    /** The legacy mod of the nearest mod class on the current stack, or {@link Degraded#OTHER}. */
    public static String ownerFromStack() {
        try {
            return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames.limit(48).map(f -> DegradedOwners.ofMod(f.getDeclaringClass()))
                    .filter(m -> m != null).findFirst().orElse(Degraded.OTHER));
        } catch (RuntimeException | LinkageError e) {
            return Degraded.OTHER;
        }
    }

    /** The mod a failure is charged to: the one {@code legacy} (an object or class, may be null) belongs to, else the first mod in the stack. */
    public static String ownerOf(Object legacy, Throwable t) {
        try {
            Class<?> cls = legacy instanceof Class<?> c ? c : legacy == null ? null : legacy.getClass();
            return cls != null ? DegradedOwners.of(cls) : ownerOfThrowable(t);
        } catch (RuntimeException | LinkageError e) {
            return "(unknown)";
        }
    }

    private static String ownerOfThrowable(Throwable t) {
        String best = null;
        for (StackTraceElement f : t.getStackTrace()) {
            String cn = f.getClassName();
            if (cn.startsWith("java.") || cn.startsWith("net.minecraft.") || cn.startsWith("dev.modding.legacyconnector.") || cn.startsWith("net.minecraftforge.") || cn.startsWith("net.neoforged.")
                    || cn.startsWith("legacyconnector.")) continue;
            best = DegradedOwners.ofClassName(cn);
            break;
        }
        return best != null ? best : "(layer)";
    }

    /** Clears the samplers (tests). */
    static void reset() {
        for (var m : SAMPLERS) m.clear();
    }
}

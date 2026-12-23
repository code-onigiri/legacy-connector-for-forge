package dev.modding.legacyconnector.core.worldgen;

import java.util.concurrent.CountDownLatch;

/**
 * Whether several instances of a mod's chunk generator build the same terrain at once as one instance does: {@link #CHUNKS} test chunks on one
 * instance, then all of them twice on several instances from as many threads. The work is cut into short slices, so real chunks are never kept
 * waiting for the whole of it: each slice runs between {@link Gate#enter} (nobody needs a chunk, and none is built until {@link Gate#leave}) and
 * {@code leave}. Inside a slice only the check's own instances run, so what the instances share with each other shows the way it did when the
 * check ran in one piece; anything real chunks leave on shared objects between two slices can only make chunks differ, which answers "no".
 *
 * @param <G> a chunk generator
 */
public final class TerrainLaneCheck<G> {
    public static final int CHUNKS = 64;
    /** Changes whenever the check does: answers of an older check are not used. */
    public static final int VERSION = 1;

    /** The generators under test. */
    public interface Generators<G> {
        /** A new instance, null when there is none. */
        G create();

        /** Builds a chunk's terrain; a value that is the same exactly when the blocks are. */
        int build(G generator, int chunkX, int chunkZ) throws Exception;
    }

    /** Lets a slice run when nothing else builds terrain. */
    public interface Gate {
        /** Waits for a quiet moment and keeps real chunks out; false: the check is no longer wanted (then no {@link #leave}). */
        boolean enter() throws InterruptedException;

        void leave();
    }

    public enum Answer {
        /** Every chunk came out the same: several instances may build terrain at once. */
        SAME,
        /** Chunks came out different: the instances share state. */
        DIFFERENT,
        /** The check itself could not be done (no second instance, a chunk failed). Holds for this session. */
        IMPOSSIBLE,
        /** The time limit was reached. Holds for this session. */
        TOO_SLOW,
        /** The level or the server went away. */
        CANCELLED
    }

    /** @param workMillis time inside slices; @param longestMillis the longest slice: the most a chunk can have waited */
    public record Outcome(Answer answer, String why, long workMillis, long longestMillis) {
    }

    private final G first;
    private final Generators<G> generators;
    private final int threads;
    private final long limitNanos;
    private long worked, longest;

    /** @param first the instance that builds the real terrain; it is only compared, never run */
    public TerrainLaneCheck(G first, Generators<G> generators, int threads, long limitMillis) {
        this.first = first;
        this.generators = generators;
        this.threads = Math.max(2, Math.min(threads, CHUNKS));
        this.limitNanos = limitMillis * 1_000_000;
    }

    private static final class Stop extends Exception {
        final Answer answer;

        Stop(Answer answer, String why) {
            super(why, null, false, false);
            this.answer = answer;
        }
    }

    private interface Slice {
        void run() throws Exception;
    }

    /** Far from anything; structure starts there are the ones the world would find. */
    private static int x(int i) {
        return 187_500 + (i % 8) * 3;
    }

    private static int z(int i) {
        return -187_500 + (i / 8) * 3;
    }

    public Outcome run(Gate gate) {
        Answer answer;
        String why = "";
        try {
            check(gate);
            answer = Answer.SAME;
        } catch (Stop s) {
            answer = s.answer;
            why = s.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            answer = Answer.CANCELLED;
            why = "interrupted";
        } catch (Exception | LinkageError | StackOverflowError | AssertionError e) {
            answer = Answer.IMPOSSIBLE;
            why = "the check failed: " + e;
        }
        return new Outcome(answer, why, worked / 1_000_000, longest / 1_000_000);
    }

    private void check(Gate gate) throws Exception {
        Object[] made = new Object[threads];
        slice(gate, () -> made[0] = instance());
        G reference = cast(made[0]);
        int[] want = new int[CHUNKS];
        long before = worked;
        for (int i = 0; i < CHUNKS; i++) {
            int n = i;
            slice(gate, () -> want[n] = generators.build(reference, x(n), z(n)));
        }
        long perChunk = (worked - before) / CHUNKS;
        // first all instances start each chunk together, then each a little after the one before and two chunks in a row: state that only
        // one step of the generator uses is shared at one time or the other
        round(gate, made, want, 1, 0);
        round(gate, made, want, 2, Math.min(perChunk, 200_000_000L) / threads);
    }

    private void round(Gate gate, Object[] made, int[] want, int row, long staggerNanos) throws Exception {
        for (int k = 0; k < threads; k++) {
            int n = k;
            slice(gate, () -> made[n] = instance());
        }
        int[] got = new int[CHUNKS];
        // instance k builds the chunks CHUNKS - 1 - k, then every threads-th before that: other chunks than its neighbours, in the opposite order
        for (int from = CHUNKS - 1; from >= 0; from -= threads * row) {
            int start = from;
            slice(gate, () -> together(made, start, row, staggerNanos, got));
            // at once, not after the round: a generator that shares state is found out early
            int differ = 0, built = 0;
            for (int i = start; i >= 0 && i > start - threads * row; i--) {
                built++;
                if (got[i] != want[i]) differ++;
            }
            if (differ > 0) throw new Stop(Answer.DIFFERENT, differ + " of " + built + " test chunks came out different when built at once (the generator shares state between instances)");
        }
    }

    private void together(Object[] made, int start, int row, long staggerNanos, int[] got) throws Stop {
        Throwable[] failed = new Throwable[threads];
        CountDownLatch go = new CountDownLatch(1);
        Thread[] workers = new Thread[threads];
        int started = 0;
        try {
            for (int k = 0; k < threads; k++) {
                int lane = k;
                Thread w = new Thread(() -> {
                    try {
                        go.await();
                        if (staggerNanos > 0 && lane > 0) java.util.concurrent.locks.LockSupport.parkNanos(staggerNanos * lane);
                        G generator = cast(made[lane]);
                        for (int r = 0; r < row; r++) {
                            int i = start - lane - r * threads;
                            if (i >= 0) got[i] = generators.build(generator, x(i), z(i));
                        }
                    } catch (Throwable e) {
                        failed[lane] = e;
                    }
                }, "Legacy Connector terrain lane check " + k);
                w.setDaemon(true);
                w.start();
                workers[k] = w;
                started++;
            }
        } finally {
            go.countDown();
            // whatever happens, no real chunk while one of these threads still builds
            boolean interrupted = false;
            for (int k = 0; k < started; ) {
                try {
                    workers[k].join();
                    k++;
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
            if (interrupted) Thread.currentThread().interrupt();
        }
        for (Throwable e : failed) if (e != null) throw new Stop(Answer.IMPOSSIBLE, "a test chunk failed on a lane: " + e);
    }

    private void slice(Gate gate, Slice work) throws Exception {
        if (worked > limitNanos) {
            throw new Stop(Answer.TOO_SLOW, "checking whether several may work at once took more than " + limitNanos / 1_000_000 + " ms; left for this session");
        }
        if (!gate.enter()) throw new Stop(Answer.CANCELLED, "no longer needed");
        long t0 = System.nanoTime();
        try {
            work.run();
        } finally {
            long took = System.nanoTime() - t0;
            worked += took;
            longest = Math.max(longest, took);
            gate.leave();
        }
    }

    private G instance() throws Stop {
        G made = generators.create();
        if (made == null || made == first || made.getClass() != first.getClass()) throw new Stop(Answer.IMPOSSIBLE, "its world provider gives no second chunk generator");
        return made;
    }

    @SuppressWarnings("unchecked")
    private G cast(Object made) {
        return (G) made;
    }
}

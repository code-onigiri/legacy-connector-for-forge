package dev.modding.legacyconnector.compat.jdk;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Stand-in for the linked multi-producer, single-consumer queues that old Netty shaded from JCTools
 * ({@code io.netty.util.internal.shaded.org.jctools.queues.MpscLinkedQueue} and its {@code atomic.MpscLinkedAtomicQueue} twin), which
 * Netty 4.1.97+ no longer ships. An unbounded lock-free queue with JCTools' extra calls; any thread may offer, one thread polls.
 */
public class MpscLinkedQueue<E> extends ConcurrentLinkedQueue<E> {
    public MpscLinkedQueue() {
    }

    /** JCTools' factory of the non-atomic queue. */
    public static <E> MpscLinkedQueue<E> newMpscLinkedQueue() {
        return new MpscLinkedQueue<>();
    }

    public boolean relaxedOffer(E e) {
        return offer(e);
    }

    public E relaxedPoll() {
        return poll();
    }

    public E relaxedPeek() {
        return peek();
    }

    public int capacity() {
        return -1;
    }

    public int drain(Consumer<E> c) {
        return drain(c, Integer.MAX_VALUE);
    }

    public int drain(Consumer<E> c, int limit) {
        int n = 0;
        for (E e; n < limit && (e = poll()) != null; n++) c.accept(e);
        return n;
    }

    public int fill(Supplier<E> s) {
        return fill(s, 4096);
    }

    public int fill(Supplier<E> s, int limit) {
        for (int i = 0; i < limit; i++) offer(s.get());
        return limit;
    }
}

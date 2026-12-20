package dev.modding.legacyconnector.core.swap;

/**
 * Re-entrancy guard of the class swap. While the layer runs a mod's override for a slot of a player, the override calls {@code super}, which is the shim's
 * method, which calls the modern method again: that nested call must run the game's own code, not the override a second time. The shim marks its own
 * forwarding to the modern method with {@link #forward}, so that a legacy caller of the method (a mod calling {@code player.move(...)}) is not dispatched a
 * second time by the mixin either.
 */
public final class SwapGuard {
    private SwapGuard() {}

    /** A marker that ends with its scope. */
    public static final class Scope implements AutoCloseable {
        private final State state;

        Scope(State state) {
            this.state = state;
        }

        @Override
        public void close() {
            if (state != null) state.pop();
        }
    }

    private static final Scope NONE = new Scope(null);

    private static final class State {
        Object[] entities = new Object[8];
        SwapSlot[] slots = new SwapSlot[8];
        int size;

        void push(Object entity, SwapSlot slot) {
            if (size == entities.length) {
                entities = java.util.Arrays.copyOf(entities, size * 2);
                slots = java.util.Arrays.copyOf(slots, size * 2);
            }
            entities[size] = entity;
            slots[size++] = slot;
        }

        void pop() {
            if (size > 0) {
                entities[--size] = null;
                slots[size] = null;
            }
        }
    }

    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);

    /** Marks {@code entity} as running {@code slot} (the shim is about to call the game's method of that slot); no cost without a class swap. */
    public static Scope forward(Object entity, SwapSlot slot) {
        if (!ClassSwaps.ACTIVE || entity == null) return NONE;
        State s = STATE.get();
        s.push(entity, slot);
        return new Scope(s);
    }

    /** Whether {@code entity} is inside {@code slot} on this thread already (a dispatch or a forwarding of the shim). */
    public static boolean inside(Object entity, SwapSlot slot) {
        if (!ClassSwaps.ACTIVE) return false;
        State s = STATE.get();
        for (int i = s.size - 1; i >= 0; i--) if (s.entities[i] == entity && s.slots[i] == slot) return true;
        return false;
    }
}

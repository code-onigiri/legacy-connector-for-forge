package dev.modding.legacyconnector.v1_12_2.client;

/**
 * Lets a callback run only when it is not already running further up the stack. A legacy screen's {@code initGui} that changes something the
 * game answers by rebuilding the screen (a window resize) would otherwise re-enter itself without end (#470); the nested call is skipped, the
 * outer one finishes the init. Not thread-safe: screens live on the render thread.
 */
public final class ReentryGuard {
    private boolean running;

    /** Runs {@code code} unless this guard's callback is already running; true when it ran. */
    public boolean run(Runnable code) {
        if (running) return false;
        running = true;
        try {
            code.run();
            return true;
        } finally {
            running = false;
        }
    }

    public boolean running() {
        return running;
    }
}

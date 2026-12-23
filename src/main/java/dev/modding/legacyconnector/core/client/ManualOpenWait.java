package dev.modding.legacyconnector.core.client;

/**
 * The client half of a container a 1.7.10 or 1.12 mod opened with its own network code ({@code player.openContainer = container}, see
 * GuiBridge.openManual and GuiBridge1122.openManual): the server names the window id, and the screen the mod's own packet builds takes it. That screen may come later
 * than the id (IC2's GuiDisplay builds it on the next client tick), so the id waits {@link #WAIT_TICKS} client ticks for it; a screen that
 * takes it late asks the server for the contents again (they went out with the open, before the menu had the id), and with none in time
 * the server is told the container is closed, so that its menu does not swallow the inventory clicks. No game types: the host does the work.
 */
public final class ManualOpenWait {
    /** What the wait does in the game. */
    public interface Host {
        /** Whether a screen showing a legacy container, or a container the mod made the client player's open one, took the window id now. */
        boolean adopt(int windowId);

        /** Asks the server to send the open menu's contents again. */
        void resync(int windowId);

        /** Tells the server that the menu with that id is closed. */
        void close(int windowId);
    }

    static final int WAIT_TICKS = 40;

    private int pending = -1;
    private int ticksLeft;

    /** The server opened a manual container with this id. */
    public void opened(int windowId, Host host) {
        if (host.adopt(windowId)) {
            pending = -1;
            return;
        }
        // a newer open replaces a waiting one: the server closed the older menu when it opened this one
        pending = windowId;
        ticksLeft = WAIT_TICKS;
    }

    /** Each client tick, and after a legacy screen opens. */
    public void tick(Host host) {
        if (pending < 0) return;
        int id = pending;
        if (host.adopt(id)) {
            pending = -1;
            host.resync(id);
            return;
        }
        if (--ticksLeft > 0) return;
        pending = -1;
        host.close(id);
    }

    /** The window id still waiting for its screen, or -1. */
    public int pending() {
        return pending;
    }
}

package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.List;

/**
 * The end of a 1.12.2 dimension transfer: the teleporter places the traveller, the client is told where that is, and only then FML's
 * PlayerChangedDimensionEvent is posted.
 */
public final class Travel1122 {
    /** Set while a transfer runs: the changed-dimension events wait there until the player was placed. */
    private static final ThreadLocal<List<Runnable>> HELD = new ThreadLocal<>();

    private Travel1122() {}

    /** Runs a transfer (the move and the placing); the changed-dimension events it causes are posted when it is over. */
    public static void run(Runnable transfer) {
        if (HELD.get() != null) {
            transfer.run(); // a teleporter that sends the player on: the outer transfer posts the events
            return;
        }
        List<Runnable> held = new ArrayList<>();
        HELD.set(held);
        try {
            transfer.run();
        } finally {
            HELD.remove();
            for (Runnable event : held) event.run();
        }
    }

    /** Posts a changed-dimension event now, or at the end of the transfer that is running. */
    public static void whenPlaced(Runnable event) {
        List<Runnable> held = HELD.get();
        if (held != null) held.add(event);
        else event.run();
    }

    /**
     * Tells a player's client the place the teleporter chose, as 1.12.2's transfer ended with {@code setPlayerLocation}. A teleporter only moves
     * the player on the server (setLocationAndAngles); the modern server puts the player back to the last place it sent when the client confirms it.
     */
    public static void syncPosition(net.minecraft.world.entity.Entity traveller) {
        if (traveller instanceof net.minecraft.server.level.ServerPlayer sp && sp.connection != null)
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot());
    }
}

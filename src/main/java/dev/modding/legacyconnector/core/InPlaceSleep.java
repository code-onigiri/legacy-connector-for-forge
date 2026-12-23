package dev.modding.legacyconnector.core;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import net.minecraft.world.entity.player.Player;

/**
 * Sleep that legacy mods start by writing the player's {@code sleeping} flag: the player lies down where it stands, without a bed. Whether it may go
 * on is asked every tick by the game.
 */
public final class InPlaceSleep {
    private static final VarHandle COUNTER = counter();

    private InPlaceSleep() {}

    private static VarHandle counter() {
        try {
            return MethodHandles.privateLookupIn(Player.class, MethodHandles.lookup()).findVarHandle(Player.class, "sleepCounter", int.class);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The player's sleep counter (mods reset it to keep a player asleep or to wake them sooner). */
    public static void setTimer(Player player, int ticks) {
        if (player != null && COUNTER != null) COUNTER.set(player, ticks);
    }

    /** Puts the player to sleep or wakes it by the flag alone: no wake-up event, and the player stays where it is. A bed it lay in is free again. */
    public static void set(Player player, boolean sleeping) {
        if (player == null || player.isSleeping() == sleeping) return;
        var at = player.position();
        if (sleeping) player.startSleeping(player.blockPosition());
        else player.stopSleeping();
        player.setPos(at.x, at.y, at.z);
        if (sleeping) setTimer(player, 0);
    }
}

package dev.modding.legacyconnector.core;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;

/** The digging state of a player's game mode: private fields that legacy mods read and write by reflection, field by field the same as the old ones. */
public final class DiggingState {
    public static final VarHandle DESTROYING = handle("isDestroyingBlock", boolean.class);
    public static final VarHandle START_TICK = handle("destroyProgressStart", int.class);
    public static final VarHandle TICKS = handle("gameTicks", int.class);
    public static final VarHandle FINISHED = handle("hasDelayedDestroy", boolean.class);
    public static final VarHandle FINISHED_TICK = handle("delayedTickStart", int.class);
    public static final VarHandle SENT_STAGE = handle("lastSentState", int.class);
    public static final VarHandle POS = handle("destroyPos", BlockPos.class);
    public static final VarHandle FINISHED_POS = handle("delayedDestroyPos", BlockPos.class);

    private DiggingState() {}

    /** Null when the game mode has no such field. */
    private static VarHandle handle(String name, Class<?> type) {
        try {
            return MethodHandles.privateLookupIn(ServerPlayerGameMode.class, MethodHandles.lookup()).findVarHandle(ServerPlayerGameMode.class, name, type);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** {@code without} for a manager that has no player. */
    public static Object read(ServerPlayer player, VarHandle handle, Object without) {
        return player == null || player.gameMode == null || handle == null ? without : handle.get(player.gameMode);
    }

    public static void write(ServerPlayer player, VarHandle handle, Object value) {
        if (player != null && player.gameMode != null && handle != null) handle.set(player.gameMode, value);
    }
}

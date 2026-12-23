package dev.modding.legacyconnector.core.permission;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/** Whose rights a command source has: the old versions had no way to run a command as another player with the source's own rights. */
public final class SourceRights {
    private SourceRights() {}

    /**
     * True when the source names a player but has less than that player's rights (a command block's or function's {@code /execute as}): the source's own
     * level decides then, not the player's.
     */
    public static boolean lessThanPlayer(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return false;
        for (int level = 1; level <= 4; level++) if (player.hasPermissions(level) && !source.hasPermission(level)) return true;
        return false;
    }
}

package dev.modding.legacyconnector.core;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A dimension change of the shims (Minecraft 1.12.2 and older): the traveller moves first, then the mod's teleporter places it. The modern game asks an event
 * that may refuse the move, and says so to nobody when it moves a player; a teleporter that ran all the same put the player at the target's coordinates in the
 * level it had never left.
 */
public final class LegacyTravel {
    private LegacyTravel() {}

    /**
     * Moves the traveller and has it placed.
     *
     * @param level the level an entity is in
     * @param move the one move; answers the traveller there (a copy, unless it is a player), or null
     * @param place the teleporter, null for none; not called when the traveller did not arrive
     * @param sync tells the client where the traveller is, also when the teleporter failed
     * @return the traveller in the target level, null when it is not there
     */
    public static <E, L> E go(L target, Function<E, L> level, Supplier<E> move, Consumer<E> place, Consumer<E> sync) {
        E arrived = move.get();
        if (arrived == null || level.apply(arrived) != target) return null;
        if (place != null) {
            try {
                place.accept(arrived);
            } finally {
                sync.accept(arrived);
            }
        }
        return arrived;
    }

    /** The move of a player; one that is refused leaves the player on what it rides. */
    public static ServerPlayer move(ServerPlayer player, ServerLevel target, double x, double y, double z) {
        var vehicle = player.getVehicle();
        player.teleportTo(target, x, y, z, player.getYRot(), player.getXRot());
        if (player.serverLevel() == target) return player;
        if (vehicle != null && !vehicle.isRemoved() && !player.isPassenger()) player.startRiding(vehicle, true);
        return null;
    }
}

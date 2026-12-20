package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR8C1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site (generic, {@code CoremodSitesR8C1122.MOVE_EVENT}): a 1.12.2 coremod answers an event of its own first thing in
 * {@code Entity.move}; a cancelled event skips the move, else the move goes on with the event's mover type and motion. A no-op without such a
 * hook (the hooks of the same place that answer nothing are {@code EntityMoveHookMixin}'s).
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class EntityMoveEventHook1122r8CMixin {
    @WrapMethod(method = "move", require = 0)
    private void legacyconnector$coremodR8cMoveEvent(MoverType type, Vec3 movement, Operation<Void> original) {
        if (!CoremodSitesR8C1122.MOVE_EVENT.listed()) {
            original.call(type, movement);
            return;
        }
        CoremodSitesR8C1122.Move move = CoremodSitesR8C1122.moveEvent((Entity) (Object) this, type, movement);
        if (move == null) original.call(type, movement);
        else if (move != CoremodSitesR8C1122.MOVE_CANCELLED) original.call(move.type(), move.movement());
    }
}

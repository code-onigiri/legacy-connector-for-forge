package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook sites (generic, {@code CoremodSites1122.MOVE_START} and {@code MOVE_DONE}): 1.12.2 coremods put a hook first in {@code Entity.move} (it notes
 * the entity's motion) and one after the block collisions (it sees the movement that happened and the one that was asked for: the position change and the
 * move argument). A no-op without such hooks. {@code collide} marks the movement's collision queries, the only ones the 1.7.10 collision-box hook
 * ({@code CoremodSites.COLLISION_BOXES}, {@link CoremodSites#movement}) answers.
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class EntityMoveHookMixin {
    @Unique
    private double legacyconnector$moveX, legacyconnector$moveY, legacyconnector$moveZ;

    @Inject(method = "move", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodMoveStart(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (!CoremodSites1122.MOVE_START.listed() && !CoremodSites1122.MOVE_DONE.listed()) return;
        Entity self = (Entity) (Object) this;
        legacyconnector$moveX = self.getX();
        legacyconnector$moveY = self.getY();
        legacyconnector$moveZ = self.getZ();
        if (CoremodSites1122.MOVE_START.listed()) CoremodSites1122.moveStart(self);
    }

    @Inject(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tryCheckInsideBlocks()V"), require = 0)
    private void legacyconnector$coremodMoveDone(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (!CoremodSites1122.MOVE_DONE.listed()) return;
        Entity self = (Entity) (Object) this;
        CoremodSites1122.moveDone(self, self.getX() - legacyconnector$moveX, self.getY() - legacyconnector$moveY, self.getZ() - legacyconnector$moveZ,
                movement.x, movement.y, movement.z);
    }

    @Inject(method = "collide", at = @At("HEAD"), require = 0)
    private void legacyconnector$collisionScopeStart(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        CoremodSites.movement(true);
    }

    @Inject(method = "collide", at = @At("RETURN"), require = 0)
    private void legacyconnector$collisionScopeEnd(Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        CoremodSites.movement(false);
    }
}

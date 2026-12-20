package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import dev.modding.legacyconnector.v1_12_2.bridge.CollisionBoxes1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.12.2's {@code Entity.move} gathered its collision boxes through {@code World.getCollisionBoxes}, which posted {@code GetCollisionBoxesEvent}
 * with the block boxes of the movement box: what a mod's handler adds there (walking on a fluid's surface, solid ropes) collides with the
 * moving entity, and what it removes (the wall behind a portal) does not. The modern movement gathers the block shapes in
 * {@code collectColliders}; the event is posted there. A no-op while no 1.12.2 handler listens.
 */
@Mixin(Entity.class)
public abstract class EntityCollisionBoxes1122Mixin {
    @WrapOperation(method = "collectColliders", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/lang/Iterable;"),
            require = 0)
    private static Iterable<VoxelShape> legacyconnector$legacyCollisionBoxes(Level level, Entity entity, AABB box,
            Operation<Iterable<VoxelShape>> original) {
        return CollisionBoxes1122.blockCollisions(entity, box, original.call(level, entity, box));
    }

    /** An entity that does not move gathers no block shapes; 1.12 still asked for its boxes (mods measure the surroundings there). */
    @ModifyExpressionValue(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"),
            require = 0)
    private List<VoxelShape> legacyconnector$legacyCollisionBoxesAtRest(List<VoxelShape> shapes, @Local(argsOnly = true) Vec3 movement) {
        if (movement.lengthSqr() == 0.0D) CollisionBoxes1122.atRest((Entity) (Object) this);
        return shapes;
    }
}

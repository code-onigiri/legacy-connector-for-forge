package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidType;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR8C1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesR8C1122.ITEM_PHYSICS_PRE}, {@code ITEM_PHYSICS_POST}, {@code ITEM_PHYSICS_BURN}): a 1.12.2
 * coremod rewrote {@code EntityItem.onUpdate} as one unit: a hook in place of the gravity check moves the item in fluids itself, the vertical
 * drag ({@code motionY *= 0.98}) is taken out and a hook in place of the bounce on the ground does drag and bounce, and a hook replaces the lava
 * check. Replayed on {@code ItemEntity.tick} as that unit, only while both the gravity hook and the drag hook are listed: the hook answers in
 * place of the game's gravity and fluid motion (any of the four branches), the game's vertical drag and bounce are left out and the drag hook
 * runs after the horizontal drag. The lava hook runs on its own at the place of 1.12's lava check. A no-op without such hooks.
 */
@CoremodHook
@Mixin(ItemEntity.class)
public abstract class ItemEntityHook1122r8CMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;applyGravity()V"), require = 0)
    private void legacyconnector$coremodR8cItemGravity(ItemEntity self, Operation<Void> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysicsTakesMotion(self)) return;
        original.call(self);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setUnderwaterMovement()V"), require = 0)
    private void legacyconnector$coremodR8cItemWaterMotion(ItemEntity self, Operation<Void> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysicsTakesMotion(self)) return;
        original.call(self);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setUnderLavaMovement()V"), require = 0)
    private void legacyconnector$coremodR8cItemLavaMotion(ItemEntity self, Operation<Void> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysicsTakesMotion(self)) return;
        original.call(self);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/FluidType;setItemMovement(Lnet/minecraft/world/entity/item/ItemEntity;)V", remap = false), require = 0)
    private void legacyconnector$coremodR8cItemFluidMotion(FluidType fluid, ItemEntity self, Operation<Void> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysicsTakesMotion(self)) return;
        original.call(fluid, self);
    }

    /** The drag after the move: the rewrite keeps the horizontal drag and takes the vertical one out (the drag hook does it). */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 0),
            require = 0)
    private Vec3 legacyconnector$coremodR8cItemDrag(Vec3 motion, double x, double y, double z, Operation<Vec3> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysics()) return original.call(motion, x, 1.0D, z);
        return original.call(motion, x, y, z);
    }

    /** The bounce on the ground: the drag hook does it in the rewrite. */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 1),
            require = 0)
    private Vec3 legacyconnector$coremodR8cItemBounce(Vec3 motion, double x, double y, double z, Operation<Vec3> original) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_PRE.listed() && CoremodSitesR8C1122.itemPhysics()) return motion;
        return original.call(motion, x, y, z);
    }

    /** After the game's drag: the drag hook (vertical drag, bounce). */
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V",
            ordinal = 0, shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodR8cItemPost(CallbackInfo ci) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_POST.listed()) CoremodSitesR8C1122.itemPhysicsPost((ItemEntity) (Object) this);
    }

    /** Where the tick asks whether the item moved to another block (1.12's lava check came with that question). */
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(D)I", ordinal = 0), require = 0)
    private void legacyconnector$coremodR8cItemBurn(CallbackInfo ci) {
        if (CoremodSitesR8C1122.ITEM_PHYSICS_BURN.listed()) CoremodSitesR8C1122.itemPhysicsBurn((ItemEntity) (Object) this);
    }
}

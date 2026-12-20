package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.v1_7_10.bridge.LegacyPathing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mobs that open doors (villagers, zombies breaking in) also open mods' wooden doors: 1.21's goal only knows its own door block, so for a legacy
 * door it asks and moves the door the way 1.7.10's door AI did. Modern doors are untouched.
 */
@Mixin(DoorInteractGoal.class)
public abstract class LegacyDoorGoalMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected BlockPos doorPos;
    @Shadow protected boolean hasDoor;

    @WrapOperation(method = "canUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/DoorBlock;isWoodenDoor(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"), require = 0)
    private boolean legacyconnector$legacyDoor(Level level, BlockPos pos, Operation<Boolean> original) {
        return original.call(level, pos) || LegacyPathing.woodenDoorAt(level, pos) != null;
    }

    @Inject(method = "isOpen", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$legacyDoorOpen(CallbackInfoReturnable<Boolean> cir) {
        if (hasDoor && LegacyPathing.woodenDoorAt(mob.level(), doorPos) != null) cir.setReturnValue(LegacyPathing.isDoorOpen(mob.level(), doorPos));
    }

    @Inject(method = "setOpen", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$legacyDoorSet(boolean open, CallbackInfo ci) {
        if (hasDoor && LegacyPathing.woodenDoorAt(mob.level(), doorPos) != null) {
            LegacyPathing.setDoorOpen(mob.level(), doorPos, open);
            ci.cancel();
        }
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR9D1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites (generic, {@link CoremodSitesR9D1122}): 1.12.2's {@code BlockDoor} places where coremods told the fluids kept in a door
 * that it opened or closed, and removed a door's partner half keeping its fluid. 1.21.1's {@link DoorBlock}: after the open-state
 * {@code setBlock} of {@code useWithoutItem}, {@code setOpen} and {@code neighborChanged}; {@code playerWillDestroy} (first thing, and its
 * {@code DoublePlantBlock.preventDropFromBottomPart} call); {@code updateShape}'s answer (the bridge's held water, no hook key). A no-op unless a
 * hook is listed or a fluid is held ({@code CoremodSitesR9D1122.doors()}).
 */
@CoremodHook
@Mixin(DoorBlock.class)
public abstract class DoorBlockHook1122r9DMixin {
    @Inject(method = "use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodR9dDoorUsed(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!CoremodSitesR9D1122.doors()) return;
        CoremodSitesR9D1122.doorToggled(CoremodSitesR9D1122.USED, level, pos);
    }

    @Inject(method = "setOpen(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodR9dDoorToggled(Entity entity, Level level, BlockState state, BlockPos pos, boolean open, CallbackInfo ci) {
        if (!CoremodSitesR9D1122.doors()) return;
        CoremodSitesR9D1122.doorToggled(CoremodSitesR9D1122.TOGGLED, level, pos);
    }

    @Inject(method = "neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodR9dDoorPowered(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving, CallbackInfo ci) {
        if (!CoremodSitesR9D1122.doors()) return;
        CoremodSitesR9D1122.doorToggled(CoremodSitesR9D1122.POWERED, level, pos);
    }

    @Inject(method = "playerWillDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodR9dLowerHalfBroken(Level level, BlockPos pos, BlockState state, Player player, CallbackInfo ci) {
        if (!CoremodSitesR9D1122.UPPER_HALF_REMOVED.listed()) return;
        CoremodSitesR9D1122.lowerHalfBroken(level, pos, state);
    }

    @WrapOperation(method = "playerWillDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/DoublePlantBlock;preventDropFromBottomPart(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)V"),
            require = 0)
    private void legacyconnector$coremodR9dPartnerBelow(Level level, BlockPos pos, BlockState state, Player player, Operation<Void> original) {
        if (!CoremodSitesR9D1122.doors()) {
            original.call(level, pos, state, player);
            return;
        }
        CoremodSitesR9D1122.partnerBelowRemoved(level, pos, state, player, () -> original.call(level, pos, state, player));
    }

    @ModifyReturnValue(method = "updateShape(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("RETURN"), require = 0)
    private BlockState legacyconnector$coremodR9dHalfShape(BlockState result, BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (!CoremodSitesR9D1122.doors()) return result;
        return CoremodSitesR9D1122.shapeUpdated(state, level, pos, result);
    }
}

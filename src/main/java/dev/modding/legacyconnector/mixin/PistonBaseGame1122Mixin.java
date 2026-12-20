package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122.PUSH_PLANNER/PUSH_PLANNED}): 1.12.2 coremods replaced the piston's push planner
 * ({@code BlockPistonStructureHelper}, made in {@code BlockPistonBase.doMove} and {@code checkForMove}) with their own and heard when a push was planned.
 * Here the planner the game makes in {@code checkIfExtend} and {@code moveBlocks} is offered to such hooks as a legacy planner; one they answer plans the
 * move. A no-op without such hooks.
 */
@CoremodHook
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseGame1122Mixin {
    @WrapOperation(method = {"checkIfExtend", "moveBlocks"}, at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/level/block/piston/PistonStructureResolver;"),
            require = 0)
    private PistonStructureResolver legacyconnector$coremodPushPlanner(Level level, BlockPos pos, Direction facing, boolean extending,
            Operation<PistonStructureResolver> original) {
        PistonStructureResolver resolver = original.call(level, pos, facing, extending);
        if (!CoremodSitesGame1122.PUSH_PLANNER.listed()) return resolver;
        return CoremodSitesGame1122.pushPlanner(level, pos, facing, extending, resolver);
    }

    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"), require = 0)
    private List<BlockPos> legacyconnector$coremodPushPlanned(PistonStructureResolver resolver, Operation<List<BlockPos>> original,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) Direction facing,
            @Local(argsOnly = true) boolean extending) {
        if (CoremodSitesGame1122.PUSH_PLANNED.listed()) CoremodSitesGame1122.pushPlanned(level, pos, facing, extending, resolver);
        return original.call(resolver);
    }
}

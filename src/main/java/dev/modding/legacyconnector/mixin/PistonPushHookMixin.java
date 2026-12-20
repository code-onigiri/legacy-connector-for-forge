package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.PISTON_PUSH}): 1.7.10 coremods decided in place of canPushBlock whether a piston may
 * move a block (blocks that hold something in place). Here a hook can only forbid a push 1.21 allows: its own rules (block entities, push
 * reactions) stay. A no-op without such hooks.
 */
@CoremodHook
@Mixin(PistonBaseBlock.class)
public abstract class PistonPushHookMixin {
    @ModifyReturnValue(method = "isPushable", at = @At("RETURN"), require = 0)
    private static boolean legacyconnector$coremodPush(boolean pushable, BlockState state, Level level, BlockPos pos, Direction movement, boolean allowDestroy,
            Direction facing) {
        if (!pushable || !CoremodSitesWorld.PISTON_PUSH.listed()) return pushable;
        return CoremodSitesWorld.pistonMayPush(state, level, pos, allowDestroy);
    }
}

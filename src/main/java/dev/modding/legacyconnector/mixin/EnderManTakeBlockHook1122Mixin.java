package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED}): 1.12.2 coremods keep an enderman from picking up a block at a position a hook protects. A no-op without such a hook.
 */
@CoremodHook
@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public abstract class EnderManTakeBlockHook1122Mixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 0)
    private boolean legacyconnector$coremodTakeAllowed(BlockState state, TagKey<Block> tag, Operation<Boolean> original, @Local Level level, @Local BlockPos pos) {
        boolean holdable = original.call(state, tag);
        return holdable && (!CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED.listed() || CoremodSitesMore1122.blockChangeAllowed(level, pos));
    }
}

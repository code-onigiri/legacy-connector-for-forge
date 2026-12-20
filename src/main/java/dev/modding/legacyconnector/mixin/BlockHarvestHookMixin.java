package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.HARVEST_START} / {@code HARVEST_END}): legacy coremods bracket the base {@code Block.harvestBlock}
 * (1.7.10 {@code func_149636_a}, 1.4.7 to 1.6.4 {@code func_71893_a}), the drops of a block a player broke. Its modern place is {@code Block.playerDestroy}
 * of vanilla blocks and of legacy blocks that keep the base harvest (the shim's {@code Block.harvestBlock} covers a legacy block's own harvest that calls
 * the base one). A no-op without such a hook.
 */
@CoremodHook
@Mixin(Block.class)
public abstract class BlockHarvestHookMixin {
    @Inject(method = "playerDestroy", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodHarvestStart(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be, ItemStack tool, CallbackInfo ci) {
        if (CoremodSitesWorld.HARVEST_START.listed()) CoremodSitesWorld.harvest(false, level, player, pos, state);
    }

    @Inject(method = "playerDestroy", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodHarvestEnd(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be, ItemStack tool, CallbackInfo ci) {
        if (CoremodSitesWorld.HARVEST_END.listed()) CoremodSitesWorld.harvest(true, level, player, pos, state);
    }
}

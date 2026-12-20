package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.SET_BLOCK_PRE/POST}): 1.7.10 coremods hooked the start and end of {@code Chunk.setBlock}
 * and {@code setBlockMetadata} (DragonAPI's set-block events, which other mods track machines and structures with). A no-op without such hooks.
 */
@CoremodHook
@Mixin(LevelChunk.class)
public abstract class LevelChunkSetBlockHookMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodSetBlockPre(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        if (CoremodSitesWorld.SET_BLOCK_PRE.listed()) CoremodSitesWorld.blockChanging((LevelChunk) (Object) this, pos, state);
    }

    @Inject(method = "setBlockState", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodSetBlockPost(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        if (CoremodSitesWorld.SET_BLOCK_POST.listed() && cir.getReturnValue() != null) CoremodSitesWorld.blockChanged((LevelChunk) (Object) this, pos);
    }
}

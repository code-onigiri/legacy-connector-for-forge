package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Drops the ticker of the block entity at a position, as the chunk does itself when the block gives none (1.16 {@code tickableBlockEntities} removals). */
@Mixin(LevelChunk.class)
public interface LevelChunkTickerAccess {
    @Invoker("removeBlockEntityTicker")
    void legacyconnector$removeBlockEntityTicker(BlockPos pos);
}

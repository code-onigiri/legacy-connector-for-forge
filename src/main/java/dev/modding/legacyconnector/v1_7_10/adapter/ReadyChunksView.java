package dev.modding.legacyconnector.v1_7_10.adapter;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * A server level for legacy per-tick ray traces: a chunk that is not fully loaded is not waited for. Its blocks read as solid stone, so a
 * trace stops at its edge: 1.7.10 loaded the chunk and saw what was there, and a sight line checked through it (a mob's line of sight, a
 * scanner looking for open sky) must not pass through terrain that is just not loaded yet. Vanilla's ray clip reads through {@code Level.getBlockState}, which loads the chunk and waits for it: Hardcore Ender
 * Expansion's Compendium casts a ray every player tick, and after a teleport into a dimension still generating the server waited on
 * a chunk for more than 40 s (the integrated server watchdog). See {@code World.unloaded} for the same rule on single reads.
 */
public final class ReadyChunksView implements BlockGetter {
    private final ServerLevel level;

    public ReadyChunksView(ServerLevel level) {
        this.level = level;
    }

    private boolean ready(BlockPos pos) {
        return legacyconnector.v1_7_10.net.minecraft.world.World.mcc$chunkReady(level, pos.getX() >> 4, pos.getZ() >> 4);
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return ready(pos) ? level.getBlockEntity(pos) : null;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return ready(pos) ? level.getBlockState(pos) : Blocks.STONE.defaultBlockState();
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return ready(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState();
    }

    @Override
    public int getHeight() {
        return level.getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return level.getMinBuildHeight();
    }
}

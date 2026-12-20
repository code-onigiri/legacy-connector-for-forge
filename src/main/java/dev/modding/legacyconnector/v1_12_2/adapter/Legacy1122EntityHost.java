package dev.modding.legacyconnector.v1_12_2.adapter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import dev.modding.legacyconnector.v1_12_2.bridge.TileEntityBridge1122;

/**
 * A host of a 1.12.2 block that has a tile entity, plain ({@link Legacy1122EntityBlock}) or a track ({@link Legacy1122EntityRailBlock}): the
 * tile entity is hosted by {@link Legacy1122BlockEntity}.
 */
public interface Legacy1122EntityHost extends Legacy1122Block, EntityBlock {
    @Nullable
    @Override
    default BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        // only the states whose legacy hasTileEntity is true get a host (see the 1.7.10 adapter: empty hosts for every
        // generated ore or plant sharing a class with a machine filled the heap)
        try {
            var placing = Legacy1122BlockEntity.mcc$placingOf(legacy());
            if (!legacy().hasTileEntity(placing != null ? placing : dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122.stateOfMeta(legacy(), state.getValue(META)))) return null;
        } catch (RuntimeException | LinkageError e) {
            // unknown: keep the host
        }
        var be = new Legacy1122BlockEntity(pos, state);
        be.mcc$adoptPlacing();
        return be;
    }

    @Nullable
    @Override
    default <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != TileEntityBridge1122.type()) return null;
        return (lvl, pos, st, be) -> ((Legacy1122BlockEntity) be).tick();
    }
}

package dev.modding.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Host of a legacy track with tile entities (Railcraft's tracks keep their kind in one): a modern rail and an entity block. */
public class LegacyEntityRailBlockAdapter extends LegacyRailBlockAdapter implements LegacyEntityHost {
    LegacyEntityRailBlockAdapter(Block legacy, BlockBehaviour.Properties properties) {
        super(legacy, properties);
    }

    @Override
    public LegacyBlockAdapter mcc$sibling(Block legacy, BlockBehaviour.Properties properties) {
        return new LegacyEntityRailBlockAdapter(legacy, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return LegacyEntityBlockAdapter.newHost((Block) legacy(), pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LegacyEntityBlockAdapter.ticker((Block) legacy(), state, type);
    }
}

package dev.modding.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;

/** A legacy block host with a tile entity that waterlogs as its vanilla counterpart does (see {@link LegacyWaterlogging}); buckets and flowing water use SimpleWaterloggedBlock. */
public class LegacyWaterloggedEntityBlockAdapter extends LegacyEntityBlockAdapter implements SimpleWaterloggedBlock {
    LegacyWaterloggedEntityBlockAdapter(Block legacy, BlockBehaviour.Properties properties) {
        super(legacy, properties);
    }

    @Override
    public LegacyBlockAdapter mcc$sibling(Block legacy, BlockBehaviour.Properties properties) {
        return new LegacyWaterloggedEntityBlockAdapter(legacy, properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    public void mcc$registerDefaultState(BlockState state) {
        super.mcc$registerDefaultState(LegacyWaterlogging.dry(state));
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return LegacyWaterlogging.fluid(state, super.getFluidState(state));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return LegacyWaterlogging.placed(super.getStateForPlacement(context), context);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return LegacyWaterlogging.updated(state, super.updateShape(state, direction, neighbor, level, pos, neighborPos), level, pos);
    }
}

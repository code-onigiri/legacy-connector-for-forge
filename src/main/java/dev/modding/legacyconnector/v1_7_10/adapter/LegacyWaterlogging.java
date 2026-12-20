package dev.modding.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Waterlogging of legacy blocks whose shape vanilla waterlogs: a mod's stairs, half slabs, fences, walls, panes and bars, ladders,
 * trapdoors, signs, chests and leaves hold a water source as their vanilla counterparts do (1.7.10 had no waterlogging, so the water was
 * gone). They get the waterloggable hosts ({@link LegacyWaterloggedBlockAdapter}, {@link LegacyWaterloggedEntityBlockAdapter}); every other
 * legacy block keeps a plain host, which flowing water still washes away (a {@code LiquidBlockContainer} never is). Legacy tracks waterlog
 * through their rail host. Legacy writes keep the water: {@code World.setBlock}/{@code setBlockMetadataWithNotify} set the property from
 * the water source at the position.
 */
public final class LegacyWaterlogging {
    private LegacyWaterlogging() {}

    /** Whether the legacy block has a shape vanilla waterlogs (by its vanilla base class, as mods extend those). */
    public static boolean waterloggable(Block legacy) {
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSlab) {
            try {
                return !legacy.isOpaqueCube(); // only the double slab is an opaque cube
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }
        return legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockStairs
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockFence
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockWall
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockPane
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockLadder
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockTrapDoor
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSign
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockChest
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockEnderChest
                || legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockLeaves;
    }

    /** {@code state} waterlogged when a water source stands at {@code pos} (states without the property unchanged). */
    public static BlockState inWater(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (state == null || !state.hasProperty(BlockStateProperties.WATERLOGGED)) return state;
        return state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    static BlockState dry(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, false) : state;
    }

    static FluidState fluid(BlockState state, FluidState otherwise) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : otherwise;
    }

    static BlockState placed(BlockState state, BlockPlaceContext context) {
        return inWater(state, context.getLevel(), context.getClickedPos());
    }

    /** Keeps the water flowing around a waterlogged block, and its water when the block's own update gives back another state of it. */
    static BlockState updated(BlockState before, BlockState after, LevelAccessor level, BlockPos pos) {
        if (!before.hasProperty(BlockStateProperties.WATERLOGGED) || !before.getValue(BlockStateProperties.WATERLOGGED)) return after;
        level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return after.hasProperty(BlockStateProperties.WATERLOGGED) ? after.setValue(BlockStateProperties.WATERLOGGED, true) : after;
    }
}

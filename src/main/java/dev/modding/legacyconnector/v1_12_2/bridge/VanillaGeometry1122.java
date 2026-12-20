package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Optional;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.state.BlockFaceShape;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.v1_12_2.adapter.Legacy1122Block;

/**
 * The per-state answers of the shim's vanilla blocks that a table cannot hold (they depend on the neighbours and the world): the boxes and
 * the redstone power of the modern state the legacy block and metadata flatten to. In a world it is the modern state at the position when
 * that is the same block (its connections and power are the world's), else the flattened state on its own.
 */
public final class VanillaGeometry1122 {
    private VanillaGeometry1122() {}

    /** The modern block a vanilla legacy block stands for, or null (a mod block, an unbound wrapper). */
    private static net.minecraft.world.level.block.Block modernOf(Block block) {
        return block.mcc$modern instanceof net.minecraft.world.level.block.Block b && !(block.mcc$modern instanceof Legacy1122Block) ? b : null;
    }

    private record At(BlockGetter getter, net.minecraft.core.BlockPos pos, BlockState state) {}

    /** The modern state (and where to ask it) for a legacy state of a vanilla block, or null. */
    private static At at(Block block, IBlockState state, IBlockAccess world, BlockPos pos) {
        var modern = modernOf(block);
        if (modern == null) return null;
        IBlockState legacy = state == null ? block.getDefaultState() : state;
        // (a metadata may flatten to another modern block: stone variants, colours; that block's state is the answer)
        BlockState flat = StatesBridge1122.toModern(legacy);
        if (flat == null) return null;
        var p = pos == null ? net.minecraft.core.BlockPos.ZERO : new net.minecraft.core.BlockPos(pos.getX(), pos.getY(), pos.getZ());
        if (world instanceof legacyconnector.v1_12_2.net.minecraft.world.World w && pos != null) {
            var access = w.mcc$access();
            if (access != null) {
                try {
                    BlockState there = access.getBlockState(p);
                    // the world's own state when it is this one (its connections, its power), else the flattened one there
                    if (there.getBlock() == flat.getBlock() && sameMeta(block, legacy, there)) return new At(access, p, there);
                    return new At(access, p, flat);
                } catch (RuntimeException | LinkageError e) {
                    // the flattened state on its own
                }
            }
        }
        return new At(EmptyBlockGetter.INSTANCE, p, flat);
    }

    private static boolean sameMeta(Block block, IBlockState legacy, BlockState there) {
        IBlockState back = StatesBridge1122.toLegacy(there);
        return back != null && back.getBlock() == block && VanillaTable1122.meta(block, back) == VanillaTable1122.meta(block, legacy);
    }

    /**
     * The outline ({@code collision} false) or collision box of a vanilla block's state, relative to the block: empty when the modern
     * block has no shape there (an empty Optional), null when the block is no vanilla one.
     */
    public static Optional<AxisAlignedBB> bounds(Block block, IBlockState state, IBlockAccess world, BlockPos pos, boolean collision) {
        At at;
        try {
            at = at(block, state, world, pos);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
        if (at == null) return null;
        try {
            var shape = collision ? at.state.getCollisionShape(at.getter, at.pos) : at.state.getShape(at.getter, at.pos);
            if (shape.isEmpty()) return Optional.empty();
            return Optional.of(AxisAlignedBB.mcc$of(shape.bounds()));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The weak ({@code strong} false) or strong redstone power a vanilla block's state gives out of a side. */
    public static int power(Block block, IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side, boolean strong) {
        if (side == null) return 0;
        try {
            At at = at(block, state, world, pos);
            if (at == null || !at.state.isSignalSource()) return 0;
            Direction d = Direction.byName(side.getName());
            if (d == null) return 0;
            return strong ? at.state.getDirectSignal(at.getter, at.pos, d) : at.state.getSignal(at.getter, at.pos, d);
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    /** The six face shapes of a table entry ("SOLID,UNDEFINED,..." in EnumFacing order: down, up, north, south, west, east). */
    public static BlockFaceShape[] faces(String s) {
        String[] parts = s.split(",");
        if (parts.length != 6) return null;
        BlockFaceShape[] out = new BlockFaceShape[6];
        for (int i = 0; i < 6; i++) out[i] = BlockFaceShape.valueOf(parts[i]);
        return out;
    }
}

package dev.modding.legacyconnector.core;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Chests of 1.4.7 to 1.12.2 had no pairing state: two chests of the same block standing side by side were one double chest, whoever placed them
 * and however (a generator's {@code setBlock(x, y, z, Blocks.chest, 0, 2)} twice). A modern chest stores the pairing as {@code type}
 * (left/right) and a facing perpendicular to the join, so a legacy placement of a lone chest next to another lone one has to put both
 * into that shape. Pure geometry over a block reader, shared by the 1.7.10 and 1.12.2 worlds (and so by every older layer riding them).
 *
 * <p>Never pairs with a chest that is already part of a pair and never makes three in a row: the new chest must have exactly one chest of
 * its block next to it, and that one must have no other chest next to it. The pair faces the way {@code BlockChest.onBlockAdded} turned it
 * ({@link LegacyFrontFacing#ofPair}); the facing the new chest was written with never counted.
 */
public final class LegacyChestJoin {
    private LegacyChestJoin() {}

    /** The new chest's state and the partner's rewritten state; the partner is null when nothing was joined. */
    public record Joined(BlockState self, BlockPos partnerPos, BlockState partner) {}

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static boolean single(BlockState s, BlockState like) {
        return s != null && s.getBlock() == like.getBlock() && s.hasProperty(ChestBlock.TYPE) && s.getValue(ChestBlock.TYPE) == ChestType.SINGLE;
    }

    /**
     * @param read the block at a position, null where it cannot be read (outside a generation region)
     * @return the joined pair, or null when {@code state} is not a lone chest or has no partner to take
     */
    public static Joined join(BlockPos p, BlockState state, Function<BlockPos, BlockState> read) {
        return join(p, state, read, at -> false);
    }

    /** @param solid whether a solid block stands at a position: the pair turns away from a wall behind either half ({@link LegacyFrontFacing#ofPair}) */
    public static Joined join(BlockPos p, BlockState state, Function<BlockPos, BlockState> read, java.util.function.Predicate<BlockPos> solid) {
        if (state == null || !(state.getBlock() instanceof ChestBlock) || !state.hasProperty(ChestBlock.TYPE)
                || state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return null;
        }
        Direction side = null;
        for (Direction d : SIDES) {
            BlockState n = read.apply(p.relative(d));
            if (n == null || n.getBlock() != state.getBlock()) continue;
            if (side != null) return null; // two chests beside it: a third would make a triple
            side = d;
        }
        if (side == null) return null;
        BlockPos np = p.relative(side);
        BlockState n = read.apply(np);
        if (!single(n, state)) return null; // already paired
        for (Direction d : SIDES) {
            BlockPos other = np.relative(d);
            if (other.equals(p)) continue;
            BlockState o = read.apply(other);
            if (o != null && o.getBlock() == state.getBlock()) return null;
        }
        Direction facing = LegacyFrontFacing.ofPair(side, n.getValue(ChestBlock.FACING), d -> solid.test(p.relative(d)) || solid.test(np.relative(d)));
        // LEFT: the partner stands at the facing's clockwise side (ChestBlock.getConnectedDirection)
        ChestType mine = side == facing.getClockWise() ? ChestType.LEFT : ChestType.RIGHT;
        return new Joined(state.setValue(ChestBlock.FACING, facing).setValue(ChestBlock.TYPE, mine), np,
                n.setValue(ChestBlock.FACING, facing).setValue(ChestBlock.TYPE, mine.getOpposite()));
    }

    /**
     * A legacy metadata write on a chest that is part of a pair: turns both halves together when the new facing is perpendicular to the join,
     * else keeps the pair as it is (the legacy value cannot say "single"; {@code toModern} would have split the pair).
     *
     * @return the new state of {@code current} and its partner, or null when {@code current} is not paired with a readable partner
     */
    public static Joined reorient(BlockPos p, BlockState current, Direction newFacing, Function<BlockPos, BlockState> read) {
        if (current == null || !(current.getBlock() instanceof ChestBlock) || !current.hasProperty(ChestBlock.TYPE)
                || current.getValue(ChestBlock.TYPE) == ChestType.SINGLE) {
            return null;
        }
        Direction join = ChestBlock.getConnectedDirection(current);
        BlockPos np = p.relative(join);
        BlockState n = read.apply(np);
        if (n == null || n.getBlock() != current.getBlock() || !n.hasProperty(ChestBlock.TYPE)
                || n.getValue(ChestBlock.TYPE) != current.getValue(ChestBlock.TYPE).getOpposite()) {
            return null;
        }
        if (newFacing == null || newFacing.getAxis() == join.getAxis() || newFacing.getAxis() == Direction.Axis.Y) newFacing = current.getValue(ChestBlock.FACING);
        ChestType mine = join == newFacing.getClockWise() ? ChestType.LEFT : ChestType.RIGHT;
        return new Joined(current.setValue(ChestBlock.FACING, newFacing).setValue(ChestBlock.TYPE, mine), np,
                n.setValue(ChestBlock.FACING, newFacing).setValue(ChestBlock.TYPE, mine.getOpposite()));
    }
}

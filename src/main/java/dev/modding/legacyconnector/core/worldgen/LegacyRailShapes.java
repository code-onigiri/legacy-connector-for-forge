package dev.modding.legacyconnector.core.worldgen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Rails connect to the rails beside them the moment they are written: {@code BlockRailBase.onBlockAdded} up to 1.12.2, {@code BaseRailBlock.onPlace}
 * today. The old game ran that for blocks written by world generation too, a generation region runs nothing, so a generator's row of rails kept the
 * one metadata it was written with and lay across its own line. This is the old algorithm (its {@code Rail} class) over a plain view of blocks,
 * because the modern one needs a {@code Level}.
 */
public final class LegacyRailShapes {
    /** The blocks around the rail; {@code get} answers null for a position that may not be read, which then holds no rail. */
    public interface View {
        BlockState get(BlockPos pos);

        void set(BlockPos pos, BlockState state);
    }

    private final View view;
    private final BlockPos pos;
    private final BlockState state;
    private final boolean straight;
    private final List<BlockPos> connections = new ArrayList<>();

    private LegacyRailShapes(View view, BlockPos pos, BlockState state) {
        this.view = view;
        this.pos = pos;
        this.state = state;
        BaseRailBlock block = (BaseRailBlock) state.getBlock();
        this.straight = block.isStraight();
        setConnections(state.getValue(block.getShapeProperty()));
    }

    public static boolean isRail(BlockState state) {
        return state != null && state.getBlock() instanceof BaseRailBlock block && state.hasProperty(block.getShapeProperty());
    }

    /** The rail just written at the position takes its shape from the rails around it, and those with a free end turn to it. */
    public static void connect(View view, BlockPos pos) {
        BlockState state = view.get(pos);
        if (isRail(state)) new LegacyRailShapes(view, pos.immutable(), state).place();
    }

    /** {@link #connect(View, BlockPos)} for one of the game's own rails a generator wrote; a mod's rail runs its own {@code onBlockAdded}. */
    public static void connect(net.minecraft.server.level.WorldGenRegion region, BlockPos pos, BlockState written) {
        if (!isRail(written) || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(written.getBlock()).getNamespace().equals("minecraft")) return;
        connect(new View() {
            @Override
            public BlockState get(BlockPos at) {
                var center = region.getCenter();
                boolean near = Math.abs((at.getX() >> 4) - center.x) <= 1 && Math.abs((at.getZ() >> 4) - center.z) <= 1;
                return near && !region.isOutsideBuildHeight(at) ? region.getBlockState(at) : null;
            }

            @Override
            public void set(BlockPos at, BlockState state) {
                region.setBlock(at, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }, pos);
    }

    private void setConnections(RailShape shape) {
        connections.clear();
        switch (shape) {
            case NORTH_SOUTH -> add(pos.north(), pos.south());
            case EAST_WEST -> add(pos.west(), pos.east());
            case ASCENDING_EAST -> add(pos.west(), pos.east().above());
            case ASCENDING_WEST -> add(pos.west().above(), pos.east());
            case ASCENDING_NORTH -> add(pos.north().above(), pos.south());
            case ASCENDING_SOUTH -> add(pos.north(), pos.south().above());
            case SOUTH_EAST -> add(pos.east(), pos.south());
            case SOUTH_WEST -> add(pos.west(), pos.south());
            case NORTH_WEST -> add(pos.west(), pos.north());
            case NORTH_EAST -> add(pos.east(), pos.north());
        }
    }

    private void add(BlockPos a, BlockPos b) {
        connections.add(a);
        connections.add(b);
    }

    private LegacyRailShapes rail(BlockPos at) {
        for (BlockPos p : new BlockPos[] {at, at.above(), at.below()}) {
            BlockState there = view.get(p);
            if (isRail(there)) return new LegacyRailShapes(view, p, there);
        }
        return null;
    }

    /** Drops the ends whose rail is gone or does not point back here. */
    private void refresh() {
        for (int i = 0; i < connections.size(); i++) {
            LegacyRailShapes other = rail(connections.get(i));
            if (other != null && other.leadsTo(pos)) connections.set(i, other.pos);
            else connections.remove(i--);
        }
    }

    private boolean leadsTo(BlockPos other) {
        for (BlockPos p : connections) if (p.getX() == other.getX() && p.getZ() == other.getZ()) return true;
        return false;
    }

    private boolean takes(LegacyRailShapes other) {
        return leadsTo(other.pos) || connections.size() != 2;
    }

    private boolean connectable(BlockPos at) {
        LegacyRailShapes other = rail(at);
        if (other == null) return false;
        other.refresh();
        return other.takes(this);
    }

    private void place() {
        boolean n = connectable(pos.north()), s = connectable(pos.south()), w = connectable(pos.west()), e = connectable(pos.east());
        RailShape shape = shape(n, s, w, e);
        // three or four rails around it: any curve that fits, in the order of an unpowered rail
        if (!straight && (n || s) && (w || e)) {
            if (s && e) shape = RailShape.SOUTH_EAST;
            else if (w && s) shape = RailShape.SOUTH_WEST;
            else if (e && n) shape = RailShape.NORTH_EAST;
            else shape = RailShape.NORTH_WEST;
        }
        write(shape);
        setConnections(shape);
        for (BlockPos end : List.copyOf(connections)) {
            LegacyRailShapes other = rail(end);
            if (other == null) continue;
            other.refresh();
            if (other.takes(this)) other.connectTo(this);
        }
    }

    private void connectTo(LegacyRailShapes other) {
        connections.add(other.pos);
        write(shape(leadsTo(pos.north()), leadsTo(pos.south()), leadsTo(pos.west()), leadsTo(pos.east())));
    }

    private RailShape shape(boolean n, boolean s, boolean w, boolean e) {
        if (!straight) {
            if (s && e && !n && !w) return RailShape.SOUTH_EAST;
            if (s && w && !n && !e) return RailShape.SOUTH_WEST;
            if (n && w && !s && !e) return RailShape.NORTH_WEST;
            if (n && e && !s && !w) return RailShape.NORTH_EAST;
        }
        if (w || e) {
            if (isRail(view.get(pos.west().above()))) return RailShape.ASCENDING_WEST;
            return isRail(view.get(pos.east().above())) ? RailShape.ASCENDING_EAST : RailShape.EAST_WEST;
        }
        if (isRail(view.get(pos.south().above()))) return RailShape.ASCENDING_SOUTH;
        return isRail(view.get(pos.north().above())) ? RailShape.ASCENDING_NORTH : RailShape.NORTH_SOUTH;
    }

    private void write(RailShape shape) {
        var property = ((BaseRailBlock) state.getBlock()).getShapeProperty();
        if (!property.getPossibleValues().contains(shape)) return;
        BlockState next = state.setValue(property, shape);
        if (next != view.get(pos)) view.set(pos, next);
    }
}

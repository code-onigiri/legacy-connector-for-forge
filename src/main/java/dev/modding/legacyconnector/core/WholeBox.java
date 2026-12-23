package dev.modding.legacyconnector.core;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A target box larger than its block's cell, as each block of a legacy multi-block answers it. Today's server refuses a click further than a block from the
 * middle of the block it names, which no legacy version did: such a click has to name the cell the look enters the box in, not the first cell on the way.
 * Boxes are in world coordinates.
 */
public final class WholeBox {
    private WholeBox() {}

    private static Vec3 meeting(AABB box, Vec3 eye, Vec3 end) {
        return box.contains(eye) ? null : box.clip(eye, end).orElse(null);
    }

    /** The cell in which the look enters {@code box}; null when it starts inside or misses. */
    public static BlockPos meetingCell(AABB box, Vec3 eye, Vec3 end) {
        Vec3 at = meeting(box, eye, end);
        return at == null ? null : BlockPos.containing(at.add(end.subtract(eye).normalize().scale(1.0E-4)));
    }

    /** Whether the game's server takes a click on {@code box} that names {@code pos}: within a block of its middle on every axis. */
    public static boolean clickAccepted(AABB box, BlockPos pos, Vec3 eye, Vec3 end) {
        Vec3 at = meeting(box, eye, end);
        if (at == null) return true;
        Vec3 d = at.subtract(Vec3.atCenterOf(pos));
        return Math.abs(d.x) <= 1 && Math.abs(d.y) <= 1 && Math.abs(d.z) <= 1;
    }

    /** Whether two blocks answer the same box (boxes given relative to their blocks differ in the last digits). */
    public static boolean same(AABB a, AABB b) {
        double e = 1.0E-6;
        return Math.abs(a.minX - b.minX) < e && Math.abs(a.minY - b.minY) < e && Math.abs(a.minZ - b.minZ) < e
                && Math.abs(a.maxX - b.maxX) < e && Math.abs(a.maxY - b.maxY) < e && Math.abs(a.maxZ - b.maxZ) < e;
    }

    /** Whether a box reaches out of the cell of {@code pos}. */
    public static boolean leaves(AABB box, BlockPos pos) {
        return box.minX < pos.getX() || box.minY < pos.getY() || box.minZ < pos.getZ()
                || box.maxX > pos.getX() + 1 || box.maxY > pos.getY() + 1 || box.maxZ > pos.getZ() + 1;
    }

    /**
     * What the block at {@code pos} answers for {@code box} along a look, relative to the block: the whole box, nothing when the look meets it in another
     * cell of the same multi-block ({@code same}), or this cell's part of it when the server would refuse the click and no other cell takes it.
     */
    public static VoxelShape target(AABB box, BlockPos pos, Vec3 eye, Vec3 end, Predicate<BlockPos> same) {
        AABB own = box.move(-pos.getX(), -pos.getY(), -pos.getZ());
        VoxelShape whole = Shapes.create(own);
        BlockPos met = meetingCell(box, eye, end);
        if (met == null || met.equals(pos)) return whole;
        if (same.test(met)) return Shapes.empty();
        if (clickAccepted(box, pos, eye, end)) return whole;
        AABB cell = new AABB(0, 0, 0, 1, 1, 1);
        return own.intersects(cell) ? Shapes.create(own.intersect(cell)) : whole;
    }
}

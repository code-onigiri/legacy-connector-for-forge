package dev.modding.legacyconnector.v1_7_10.bridge;

import legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Projectile block collisions for coremod hooks ({@link CoremodSitesWorld#ARROW_BOX}, {@link CoremodSitesWorld#PROJECTILE_TRACE},
 * {@link CoremodSitesWorld#ARROW_TRACE}). The hooks return 1.7.10's answer when no listener changed it; then the game's own (finer) shape or hit
 * stays, and only an answer that differs replaces it.
 */
public final class CoremodProjectiles {
    private CoremodProjectiles() {
    }

    private static boolean own(Entity entity) {
        return entity.level() instanceof ServerLevel sl && sl.getServer() != null && sl.getServer().isSameThread();
    }

    /** The collision shape an arrow tests at a block: the hooks' box when it differs from the block's own 1.7.10 box. */
    public static VoxelShape arrowShape(Entity arrow, BlockPos pos, VoxelShape shape) {
        if (!CoremodSitesWorld.ARROW_BOX.active() || !own(arrow)) return shape;
        Object legacy = EntityBridge.wrap(arrow);
        if (legacy == null) return shape;
        var world = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(arrow.level());
        AxisAlignedBB own = null;
        try {
            var block = BlockBridge.legacyBlock(arrow.level().getBlockState(pos));
            if (block != null) own = block.getCollisionBoundingBoxFromPool(world, pos.getX(), pos.getY(), pos.getZ());
        } catch (RuntimeException ignored) {
        }
        Object[] answer = CoremodSitesWorld.ARROW_BOX.answer(legacy, world, pos.getX(), pos.getY(), pos.getZ());
        if (answer == null) return shape;
        Object r = answer[0];
        if (r == own || r instanceof AxisAlignedBB box && own != null && same(box, own)) return shape;
        if (!(r instanceof AxisAlignedBB box)) return r == null ? Shapes.empty() : shape;
        return Shapes.create(new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ).move(-pos.getX(), -pos.getY(), -pos.getZ()));
    }

    private static boolean same(AxisAlignedBB a, AxisAlignedBB b) {
        return a.minX == b.minX && a.minY == b.minY && a.minZ == b.minZ && a.maxX == b.maxX && a.maxY == b.maxY && a.maxZ == b.maxZ;
    }

    /** The block hit of a projectile's move: the hooks' hit when it is another block or side than the game's (or none). */
    public static BlockHitResult trace(Entity projectile, Vec3 from, Vec3 to, BlockHitResult hit, boolean arrow) {
        var site = arrow ? CoremodSitesWorld.ARROW_TRACE : CoremodSitesWorld.PROJECTILE_TRACE;
        if (!site.active() || !own(projectile)) return hit;
        Object legacy = EntityBridge.wrap(projectile);
        if (legacy == null) return hit;
        var a = legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(from.x, from.y, from.z);
        var b = legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(to.x, to.y, to.z);
        Object[] answer = arrow ? site.answer(legacy, a, b, false, true, false) : site.answer(legacy, a, b);
        if (answer == null) return hit;
        boolean missed = hit.getType() == HitResult.Type.MISS;
        if (!(answer[0] instanceof MovingObjectPosition mop) || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            if (answer[0] != null || missed) return hit; // an entity hit is the game's own entity check
            return BlockHitResult.miss(to, hit.getDirection(), hit.getBlockPos());
        }
        Direction side = Direction.from3DDataValue(mop.sideHit);
        BlockPos pos = new BlockPos(mop.blockX, mop.blockY, mop.blockZ);
        if (!missed && hit.getBlockPos().equals(pos) && hit.getDirection() == side) return hit;
        Vec3 location = mop.hitVec != null ? new Vec3(mop.hitVec.xCoord, mop.hitVec.yCoord, mop.hitVec.zCoord) : Vec3.atCenterOf(pos);
        return new BlockHitResult(location, side, pos, false);
    }
}

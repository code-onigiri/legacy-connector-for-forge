package dev.modding.legacyconnector.v1_7_10.bridge;

import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityPiston;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.core.degraded.LegacyCall;

/**
 * A mod's own moving-piston tile entity (a subclass of {@code TileEntityPiston}) at a moving-piston block. Mods with pistons of their own
 * (pistons that push several blocks, or push further than one block) put the vanilla moving block with their own subclass of the vanilla
 * tile entity there; it carries the block in fields of its own, moves it over several ticks and puts it (and the piston's rod or head) in
 * place when it is done. The modern moving piston only knows the vanilla fields, so converting the mod's tile entity into one lost the
 * carried block (pushed blocks vanished). This one keeps the mod's tile entity: it ticks with the mod's {@code updateEntity} (not the
 * modern move), the mod's tile entity renderer draws it, and legacy code reading the tile entity there gets the mod's object back.
 *
 * <p>Some mods put a tile entity of their own that is no {@code TileEntityPiston} at all at the vanilla moving block (a plain tile entity
 * with its own move, rod and head). The moving block hosted any tile entity set there in 1.7.10 and earlier, so such a one is kept the same
 * way; the modern fields then only say "nothing carried".
 */
public final class LegacyMovingPiston1710 extends PistonMovingBlockEntity {
    private final legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity legacy;

    public LegacyMovingPiston1710(BlockPos pos, BlockState state, legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity legacy) {
        super(pos, state, moved(legacy), direction(legacy), extending(legacy), head(legacy));
        this.legacy = legacy;
    }

    /** True for a mod's own subclass of the vanilla moving-piston tile entity (the vanilla class itself becomes a modern moving piston). */
    public static boolean isModOwn(TileEntityPiston piston) {
        return piston != null && piston.getClass() != TileEntityPiston.class;
    }

    public legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity legacy() {
        return legacy;
    }

    /** One tick of the mod's tile entity, on both sides as in 1.7.10 (in place of the modern moving piston's tick). */
    public void legacyTick(Level level) {
        if (legacy.isInvalid()) return;
        if (legacy.worldObj == null || legacy.worldObj.mcc$level() != level) legacy.worldObj = World.mcc$wrap(level);
        legacy.xCoord = getBlockPos().getX();
        legacy.yCoord = getBlockPos().getY();
        legacy.zCoord = getBlockPos().getZ();
        try {
            legacy.updateEntity();
        } catch (RuntimeException | LinkageError failure) {
            LegacyCall.failed(legacy instanceof TileEntityPiston ? "TileEntityPiston.updateEntity" : "TileEntity.updateEntity", legacy, failure, null);
        }
    }

    // The modern fields only serve collision and a save in the middle of a move: what the vanilla getters of the mod's tile entity say,
    // air when the mod keeps the block in fields of its own.
    private static BlockState moved(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity tile) {
        if (!(tile instanceof TileEntityPiston legacy)) return Blocks.AIR.defaultBlockState();
        try {
            var block = legacy.getStoredBlockID();
            if (block != null) return BlockBridge.toModern(block, legacy.getBlockMetadata());
        } catch (RuntimeException | LinkageError ignored) {
            // the mod's getters need its world: none yet
        }
        return Blocks.AIR.defaultBlockState();
    }

    private static Direction direction(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity tile) {
        if (!(tile instanceof TileEntityPiston legacy)) return Direction.UP;
        try {
            return Direction.from3DDataValue(legacy.getPistonOrientation());
        } catch (RuntimeException | LinkageError e) {
            return Direction.UP;
        }
    }

    private static boolean extending(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity tile) {
        if (!(tile instanceof TileEntityPiston legacy)) return true;
        try {
            return legacy.isExtending();
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    private static boolean head(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity tile) {
        if (!(tile instanceof TileEntityPiston legacy)) return false;
        try {
            return legacy.shouldPistonHeadBeRendered();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}

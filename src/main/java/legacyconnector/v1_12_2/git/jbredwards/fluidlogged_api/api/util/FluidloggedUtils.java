package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.block.IFluidloggable;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.event.FluidloggedEvent;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid.ICompatibleFluid;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.BlockLiquid;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.state.BlockFaceShape;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidBlock;
import dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122;

/**
 * The 1.12.2 library API's entry points, on 1.21.1's own fluid states. Reads answer the modern fluid of the block (a waterlogged block's water);
 * writes waterlog or drain the block the way the game does ({@code BlockStateProperties.WATERLOGGED}), after the library's event and the block's
 * own {@link IFluidloggable#onFluidChange} callback, so mods' rules still decide. What 1.21.1 cannot hold is refused (false), never faked:
 * a fluid other than water, a flowing (non-source) fluid, a block without a waterlogged state (except doors, whose water is kept beside the
 * block: {@code HeldFluids1122}), and draining water that is part of the block
 * itself (seagrass, kelp, bubble columns). The library's own chunk storage, flow code and rendering are not used: fluids flow, render and
 * collide through the modern game.
 */
public final class FluidloggedUtils {
    private FluidloggedUtils() {}

    public static FluidState getFluidState(IBlockAccess world, BlockPos pos) {
        return getFluidState(world, pos, world.getBlockState(pos));
    }

    public static FluidState getFluidState(IBlockAccess world, BlockPos pos, IBlockState state) {
        return isFluid(state) ? FluidState.of(state) : FluidState.get(world, pos);
    }

    public static FluidState getFluidState(Chunk chunk, BlockPos pos) {
        return getFluidState(chunk, pos, chunk.getBlockState(pos));
    }

    public static FluidState getFluidState(Chunk chunk, BlockPos pos, IBlockState state) {
        return isFluid(state) ? FluidState.of(state) : FluidState.getFromProvider(chunk, pos);
    }

    public static IBlockState getFluidOrReal(IBlockAccess world, BlockPos pos) {
        return getFluidOrReal(world, pos, world.getBlockState(pos));
    }

    public static IBlockState getFluidOrReal(IBlockAccess world, BlockPos pos, IBlockState state) {
        if (isFluid(state)) return state;
        FluidState fluidState = FluidState.get(world, pos);
        return fluidState.isEmpty() ? state : fluidState.getState();
    }

    public static IBlockState getFluidOrReal(Chunk chunk, BlockPos pos) {
        return getFluidOrReal(chunk, pos, chunk.getBlockState(pos));
    }

    public static IBlockState getFluidOrReal(Chunk chunk, BlockPos pos, IBlockState state) {
        if (isFluid(state)) return state;
        FluidState fluidState = FluidState.getFromProvider(chunk, pos);
        return fluidState.isEmpty() ? state : fluidState.getState();
    }

    /** Removes the fluid at a position: a fluid block becomes air, a block holding water is drained. */
    public static boolean setFluidToAir(World world, BlockPos pos, IBlockState here, int blockFlags) {
        IBlockState state = here != null ? here : world.getBlockState(pos);
        return isFluid(state) ? world.setBlockState(pos, dev.modding.legacyconnector.v1_12_2.bridge.Vanilla1122.airState(), blockFlags)
                : setFluidState(world, pos, state, FluidState.EMPTY, false, blockFlags);
    }

    public static boolean setFluidState(World world, BlockPos pos, IBlockState here, FluidState fluidState, boolean checkVaporize) {
        return setFluidState(world, pos, here, fluidState, checkVaporize, 3);
    }

    /**
     * Puts a fluid into the block at a position (or drains it with {@link FluidState#EMPTY}). As in the library: refused when the block is a
     * fluid itself or nothing changes; {@link FluidloggedEvent} decides first (a result other than DEFAULT is the answer), a vaporizing fluid
     * only vaporizes, then the block's {@link IFluidloggable#onFluidChange} may handle it. What is left is applied to the modern state.
     */
    public static boolean setFluidState(World world, BlockPos pos, IBlockState here, FluidState fluidState, boolean checkVaporize, int blockFlags) {
        if (world == null || pos == null || fluidState == null || world.isOutsideBuildHeight(pos)) return false;
        if (here == null) here = world.getBlockState(pos);
        if (fluidState != FluidState.EMPTY && !fluidState.isEmpty() && isFluid(here)) return false;
        if (FluidState.get(world, pos).equals(fluidState) || fluidState.isEmpty() && FluidState.get(world, pos).isEmpty()) return false;
        pos = pos.toImmutable();
        FluidloggedEvent event = new FluidloggedEvent(world, world.getChunk(pos), pos, here, fluidState, checkVaporize, blockFlags);
        if (MinecraftForge.EVENT_BUS.post(event) && event.getResult() != legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event.Result.DEFAULT) {
            return event.getResult() == legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW;
        }
        if (event.doesVaporize()) {
            playVaporizeEffects(world, pos, event.getFluidStack());
            return true;
        }
        if (here.getBlock() instanceof IFluidloggable fluidloggable) {
            EnumActionResult result = fluidloggable.onFluidChange(world, pos, here, event.fluidState, event.blockFlags);
            if (result != EnumActionResult.PASS) return result == EnumActionResult.SUCCESS;
        }
        return FluidloggedBridge1122.apply(world, pos, event.fluidState, event.blockFlags);
    }

    /** Applies a fluid without the event and the block's callback (the library's internal setter). */
    public static void setFluidState_Internal(World world, Chunk chunk, IBlockState here, BlockPos pos, FluidState fluidState, int blockFlags) {
        FluidloggedBridge1122.apply(world, pos, fluidState, blockFlags);
    }

    /** Light follows block and fluid changes on its own in 1.21.1; this only asks the light engine to look at the position again. */
    public static void relightFluidBlock(World world, BlockPos pos, FluidState fluidState) {
        FluidloggedBridge1122.relight(world, pos);
    }

    public static void relightFluidBlock(World world, BlockPos pos, Chunk chunk, FluidState fluidState) {
        FluidloggedBridge1122.relight(world, pos);
    }

    /** Tells the neighbours (and the fluid itself, through its modern tick) that the fluid at a position changed. */
    public static void notifyFluids(World world, BlockPos pos, FluidState fluidState, boolean notifyHere, EnumFacing... except) {
        EnumSet<EnumFacing> sides = EnumSet.allOf(EnumFacing.class);
        if (except != null) for (EnumFacing f : except) if (f != null) sides.remove(f);
        FluidloggedBridge1122.notifyFluids(world, pos, notifyHere, sides);
    }

    public static boolean canFluidFlow(IBlockAccess access, BlockPos pos, IBlockState here, EnumFacing side) {
        pos = pos.toImmutable();
        if (here.getBlock() instanceof IFluidloggable fluidloggable) return fluidloggable.canFluidFlow(access, pos, here, side);
        return here.getBlockFaceShape(access, pos, side) != BlockFaceShape.SOLID;
    }

    public static boolean isCompatibleFluid(Fluid fluid1, Fluid fluid2) {
        if (fluid1 == null || fluid2 == null) return false;
        if (fluid1.equals(fluid2)) return true;
        int compat1 = fluid1 instanceof ICompatibleFluid c ? c.getFluidCompatibility(fluid2) : 0;
        int compat2 = fluid2 instanceof ICompatibleFluid c ? c.getFluidCompatibility(fluid1) : 0;
        return (compat1 == compat2 ? compat1 : Math.max(compat1, compat2) - Math.min(compat1, compat2)) > 0;
    }

    public static boolean isCompatibleFluid(FluidState fluidState1, FluidState fluidState2) {
        return isCompatibleFluid(fluidState1.getFluid(), fluidState2.getFluid());
    }

    public static Fluid getFluidFromState(IBlockState state) {
        if (state == null) return null;
        if (state.getBlock() instanceof IFluidBlock fluidBlock) return fluidBlock.getFluid();
        Material material = state.getMaterial();
        return material == Material.WATER ? FluidRegistry.WATER : material == Material.LAVA ? FluidRegistry.LAVA : null;
    }

    public static Fluid getFluidFromBlock(Block block) {
        if (block instanceof IFluidBlock fluidBlock) return fluidBlock.getFluid();
        return block == null ? null : getFluidFromState(block.getDefaultState());
    }

    public static boolean isFluid(IBlockState state) {
        if (state == null) return false;
        if (state.getBlock() instanceof IFluidBlock) return true;
        Material material = state.getMaterial();
        return material == Material.WATER || material == Material.LAVA;
    }

    public static boolean isFluid(Block block) {
        if (block instanceof IFluidBlock) return true;
        return block != null && isFluid(block.getDefaultState());
    }

    public static boolean isStateFluidloggable(IBlockState state, IBlockAccess world, BlockPos pos, FluidState fluid) {
        return fluid.isFluidloggable() && fluid.getFluidBlockHandler().isStateFluidloggable(state, world, pos, fluid);
    }

    public static boolean canCreateSource(IBlockState state, World world, BlockPos pos) {
        boolean def = state.getBlock() instanceof BlockLiquid ? state.getMaterial() == Material.WATER
                : state.getBlock() instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.BlockFluidClassic classic && FluidloggedBridge1122.createsSources(classic);
        return legacyconnector.v1_12_2.net.minecraftforge.event.ForgeEventFactory.canCreateFluidSource(world, pos, state, def);
    }

    /**
     * Whether a (flowing) fluid fits into a block: it flows in through the face it comes down to, or its box above the block's collision boxes
     * does not cover the block's whole area.
     */
    public static boolean canFluidOccupy(IBlockState actualState, IBlockAccess world, BlockPos pos, FluidState fluidState) {
        if (canFluidFlow(world, pos, actualState, fluidState.getDownDensityFace())) return true;
        if (!fluidState.isValid()) return false;
        World real = FluidloggedBridge1122.world(world);
        if (real == null) return false;
        AxisAlignedBB fluidBox = fluidState.getFluidBox(world, pos);
        List<AxisAlignedBB> colliding = new ArrayList<>();
        actualState.addCollisionBoxToList(real, pos, fluidBox, colliding, null, true);
        colliding.removeIf(bb -> bb.maxY < fluidBox.maxY || bb.minY > fluidBox.minY);
        if (colliding.isEmpty()) return true;
        java.awt.geom.Rectangle2D cell = new java.awt.geom.Rectangle2D.Double(pos.getX(), pos.getZ(), 1.0, 1.0);
        java.awt.geom.Rectangle2D[] trimmed = colliding.stream()
                .map(bb -> (java.awt.geom.Rectangle2D) new java.awt.geom.Rectangle2D.Double(bb.minX, bb.minZ, bb.maxX - bb.minX, bb.maxZ - bb.minZ))
                .map(cell::createIntersection).toArray(java.awt.geom.Rectangle2D[]::new);
        double total = 0.0, overlapping = 0.0;
        for (int i = 0; i < trimmed.length; i++) {
            total += trimmed[i].getWidth() * trimmed[i].getHeight();
            for (int j = i + 1; j < trimmed.length; j++) {
                if (trimmed[i].intersects(trimmed[j])) {
                    java.awt.geom.Rectangle2D overlap = trimmed[i].createIntersection(trimmed[j]);
                    overlapping += overlap.getWidth() * overlap.getHeight();
                }
            }
        }
        return total - overlapping < 1.0;
    }

    public static void playVaporizeEffects(World world, BlockPos pos, FluidStack fluidStack) {
        if (!world.isRemote && fluidStack != null && fluidStack.getFluid() != null) fluidStack.getFluid().vaporize(null, world, pos, fluidStack);
    }

    @Deprecated
    public static boolean isFluidloggableFluid(Block fluid) {
        return FluidState.of(fluid).isFluidloggable();
    }

    @Deprecated
    public static boolean isFluidloggableFluid(IBlockState fluid, World world, BlockPos pos) {
        return FluidState.of(fluid).isFluidloggable();
    }

    @Deprecated
    public static boolean isStateFluidloggable(IBlockState state, World world, BlockPos pos, Fluid fluid) {
        return isStateFluidloggable(state, world, pos, FluidState.of(fluid));
    }
}

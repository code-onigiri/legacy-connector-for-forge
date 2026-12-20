package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid.IFlowCostFluid;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid.IFluidloggableFluid;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.BlockDynamicLiquid;
import legacyconnector.v1_12_2.net.minecraft.block.BlockLiquid;
import legacyconnector.v1_12_2.net.minecraft.block.BlockStaticLiquid;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.BlockFluidBase;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.BlockFluidFinite;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidBlock;
import org.apache.commons.lang3.tuple.Pair;
import dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122;

/**
 * The 1.12.2 library API's fluid state: a fluid and the state of its fluid block. The library kept one per position inside any block (its own
 * chunk capability); the bridge reads and writes the modern fluid state of the block instead (waterlogging), see
 * {@link FluidloggedBridge1122}. {@link #get} answers the fluid held by a block that is not itself a fluid block; a waterloggable block
 * holds water sources only, so that is the only fluid it can answer.
 */
public class FluidState extends Pair<Fluid, IBlockState> implements it.unimi.dsi.fastutil.objects.Object2ObjectMap.Entry<Fluid, IBlockState> {
    /** Kept for callers of the library's API; the bridge never reads it (a block change keeps the modern fluid as 1.21 does). */
    public static final ThreadLocal<Object> removeOnBlockChange = new ThreadLocal<>();
    public static final FluidState EMPTY = new EmptyFluidState();

    /** Legacy states are interned, so their fluid states are cached as the library did. */
    private static final Map<IBlockState, FluidState> OF_STATE = new ConcurrentHashMap<>();

    protected final Fluid fluid;
    protected final IBlockState state;
    protected byte level = -1;
    protected byte meta = -1;
    protected float fluidHeight = Float.MAX_VALUE;
    protected int propsKey = -1;

    protected FluidState(Fluid fluidIn, IBlockState stateIn) {
        this.fluid = fluidIn;
        this.state = stateIn;
    }

    /** The fluid state of a fluid and one of its block states (the bridge's way in). */
    public static FluidState mcc$of(Fluid fluid, IBlockState state) {
        if (fluid == null || state == null) return EMPTY;
        FluidState plain = of(state);
        return !plain.isEmpty() && fluid.equals(plain.getFluid()) ? plain : new FluidState(fluid, state);
    }

    public static FluidState of(Fluid fluid) {
        return fluid != null ? of(fluid.getBlock()) : EMPTY;
    }

    public static FluidState of(Block block) {
        return block != null ? of(block.getDefaultState()) : EMPTY;
    }

    public static FluidState of(IBlockState stateIn) {
        if (stateIn == null) return EMPTY;
        IBlockState state = stateIn instanceof legacyconnector.v1_12_2.net.minecraftforge.common.property.IExtendedBlockState extended
                && extended.getClean() != null ? extended.getClean() : stateIn;
        FluidState known = OF_STATE.get(state);
        if (known != null) return known;
        Fluid fluid = FluidloggedUtils.getFluidFromState(state);
        FluidState out;
        if (fluid == null) {
            out = EMPTY;
        } else {
            Block fluidBlock = fluid.getBlock();
            IProperty<Integer> level = levelProperty(state);
            // a block of the water or lava material that is not the fluid's own block (a plant of a fluid block mod): the fluid at its level
            out = fluidBlock != null && fluidBlock != state.getBlock() && !(fluidBlock instanceof BlockLiquid) && fluidBlock instanceof IFluidBlock && level != null
                    ? of(fluid).withLevel(state.getValue(level))
                    : new FluidState(fluid, state);
        }
        OF_STATE.put(state, out);
        return out;
    }

    /** The fluid a block that is not itself a fluid holds at a position (a waterlogged block's water), or {@link #EMPTY}. */
    public static FluidState get(IBlockAccess world, int x, int y, int z) {
        return get(world, new BlockPos(x, y, z));
    }

    public static FluidState get(IBlockAccess world, BlockPos pos) {
        return world == null || pos == null ? EMPTY : FluidloggedBridge1122.stored(world, pos);
    }

    /** The client world's (client only, as in the library). */
    public static FluidState get(BlockPos pos) {
        return get(FluidloggedBridge1122.clientWorld(), pos);
    }

    /** The fluid held at a position of a chunk or world (the library's capability providers); other providers hold none. */
    public static FluidState getFromProvider(ICapabilityProvider provider, int x, int y, int z) {
        return getFromProvider(provider, new BlockPos(x, y, z));
    }

    public static FluidState getFromProvider(ICapabilityProvider provider, BlockPos pos) {
        if (provider instanceof legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk chunk) return get(chunk.getWorld(), pos);
        if (provider instanceof IBlockAccess access) return get(access, pos);
        return EMPTY;
    }

    public static FluidState deserialize(int serialized) {
        return of(Block.getStateById(serialized));
    }

    public int serialize() {
        return Block.getStateId(getState());
    }

    public boolean isEmpty() {
        return false;
    }

    public Fluid getFluid() {
        return fluid;
    }

    public IBlockState getState() {
        return state;
    }

    public int getMetadata() {
        return meta != -1 ? meta : (meta = (byte) getBlock().getMetaFromState(getState()));
    }

    /** A fluid block: Forge's or a vanilla liquid (the library made vanilla liquids Forge fluid blocks). */
    public final boolean isValid() {
        Block block = getBlock();
        return block instanceof IFluidBlock || block instanceof BlockLiquid;
    }

    public final IFluidBlock getFluidBlock() {
        Block block = getBlock();
        return block instanceof IFluidBlock own ? own : FluidloggedBridge1122.vanillaFluidBlock(this);
    }

    /**
     * Whether this fluid can be kept inside other blocks. On 1.21.1 a block holds only water (waterlogging), so only water passes; the fluid
     * block's own {@link IFluidloggableFluid} answer is asked on top.
     */
    public final boolean isFluidloggable() {
        return FluidloggedBridge1122.canBeHeldInBlocks(this) && getFluidBlockHandler().isFluidloggableFluid(this);
    }

    public final IFluidloggableFluid getFluidBlockHandler() {
        return getBlock() instanceof IFluidloggableFluid own ? own : IFluidloggableFluid.DEFAULT;
    }

    public Block getBlock() {
        return getState().getBlock();
    }

    public Material getMaterial() {
        return getState().getMaterial();
    }

    public int getLevel() {
        if (level != -1) return level;
        IProperty<Integer> property = levelProperty(getState());
        return level = (byte) (property == null ? 0 : getState().getValue(property));
    }

    public int getWrappedLevel(World world) {
        return getBlock() instanceof BlockLiquid && getLevel() >= 8 ? getFlowCost(world) : getLevel();
    }

    public boolean isSource() {
        return isValid() && getLevel() == (getBlock() instanceof BlockFluidFinite ? getQuantaPerBlock() - 1 : 0);
    }

    public FluidState toSource() {
        return withLevel(0);
    }

    public FluidState withLevel(int newLevel) {
        IProperty<Integer> property = levelProperty(getState());
        if (property == null || !property.getAllowedValues().contains(newLevel)) return this;
        return of(withInt(getState(), property, newLevel));
    }

    public FluidState addLevel(int toAdd) {
        return getBlock() instanceof BlockFluidFinite ? withLevel(Math.max(getLevel() - toAdd, 0))
                : withLevel(Math.max(0, Math.min(getLevel() + toAdd, getQuantaPerBlock() - 1)));
    }

    public FluidState toFlowing() {
        return getBlock() instanceof BlockStaticLiquid ? of(BlockLiquid.getFlowingBlock(getMaterial())).withLevel(getLevel()) : this;
    }

    public FluidState toStatic() {
        return getBlock() instanceof BlockDynamicLiquid ? of(BlockLiquid.getStaticBlock(getMaterial())).withLevel(getLevel()) : this;
    }

    public float getQuantaFraction() {
        return getBlock() instanceof BlockFluidBase base ? FluidloggedBridge1122.quantaFraction(base) : 8.0F / 9.0F;
    }

    public int getQuantaPerBlock() {
        return getBlock() instanceof BlockFluidBase base ? base.getQuantaPerBlock() : 8;
    }

    public float getQuantaPerBlockFloat() {
        return getQuantaPerBlock();
    }

    public int getQuantaValue() {
        return getBlock() instanceof BlockFluidFinite ? getLevel() + 1 : getQuantaPerBlock() - getLevel();
    }

    public final int getQuantaValue(IBlockAccess world, BlockPos pos) {
        if (world.isAirBlock(pos)) return 0;
        FluidState there = FluidloggedUtils.getFluidState(world, pos);
        return FluidloggedUtils.isCompatibleFluid(this, there) ? there.getQuantaValue() : -1;
    }

    public final int getQuantaValueAbove(IBlockAccess world, BlockPos pos, int aboveThis) {
        int remaining = getQuantaValue(world, pos);
        return remaining <= aboveThis ? -1 : remaining;
    }

    public final int getQuantaValueBelow(IBlockAccess world, BlockPos pos, int belowThis) {
        int remaining = getQuantaValue(world, pos);
        return remaining >= belowThis ? -1 : remaining;
    }

    public int getFlowCost(World world) {
        return getBlock() instanceof IFlowCostFluid cost ? cost.getFlowCost(this, world) : 1;
    }

    public int getDensity() {
        return getBlock() instanceof BlockFluidBase base ? base.getDensity() : getFluid().getDensity();
    }

    public int getTemperature() {
        return getFluid().getTemperature();
    }

    public int getDensityDir() {
        return getBlock() instanceof BlockFluidBase base ? base.getDensityDir() : -1;
    }

    /** Forge fluid blocks keep their displacement table to themselves on the shim; no displacements are reported. */
    public Map<Block, Boolean> getDisplacements() {
        return Collections.emptyMap();
    }

    public float getHeight() {
        if (fluidHeight != Float.MAX_VALUE) return fluidHeight;
        if (getBlock() instanceof BlockLiquid) return fluidHeight = 1.0F - BlockLiquid.getLiquidHeightPercent(getLevel() >= 8 ? 1 : getLevel());
        if (isValid()) return fluidHeight = getQuantaValue() * getQuantaFraction() / getQuantaPerBlockFloat();
        if (isEmpty()) throw new UnsupportedOperationException("Cannot get fluid height from empty FluidState!");
        return fluidHeight = getQuantaFraction();
    }

    public float getActualHeight(IBlockAccess world, BlockPos pos) {
        EnumFacing side = getUpDensityFace();
        if (!FluidloggedUtils.canFluidFlow(world, pos, world.getBlockState(pos), side)) return getHeight();
        BlockPos offset = pos.offset(side);
        IBlockState above = world.getBlockState(offset);
        return FluidloggedUtils.canFluidFlow(world, offset, above, side.getOpposite())
                && FluidloggedUtils.isCompatibleFluid(FluidloggedUtils.getFluidState(world, offset, above), this) ? 1.0F : getHeight();
    }

    public AxisAlignedBB getFluidBox(IBlockAccess access, BlockPos pos) {
        double height = getActualHeight(access, pos);
        return getFluid().isLighterThanAir()
                ? new AxisAlignedBB(pos.getX(), pos.getY() + 1 - height, pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1)
                : new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height, pos.getZ() + 1);
    }

    public FluidStack createFluidStack() {
        return getBlock() instanceof BlockFluidFinite
                ? new FluidStack(getFluid(), (int) Math.floor(getQuantaValue() / getQuantaPerBlockFloat() * 1000.0F))
                : new FluidStack(getFluid(), isSource() ? 1000 : 0);
    }

    public EnumFacing getDownDensityFace() {
        return getDensityDir() < 0 ? EnumFacing.DOWN : EnumFacing.UP;
    }

    public EnumFacing getUpDensityFace() {
        return getDensityDir() < 0 ? EnumFacing.UP : EnumFacing.DOWN;
    }

    @Override
    public final Fluid getLeft() {
        return getFluid();
    }

    @Override
    public final IBlockState getRight() {
        return getState();
    }

    @Override
    public final IBlockState getValue() {
        return getState();
    }

    @Override
    public final IBlockState setValue(IBlockState value) {
        throw new UnsupportedOperationException();
    }

    /** The integer property named "level" of a fluid block's state (vanilla liquids and Forge fluid blocks each declare their own), or null. */
    @SuppressWarnings("unchecked")
    static IProperty<Integer> levelProperty(IBlockState state) {
        if (state == null) return null;
        for (IProperty<?> p : state.getPropertyKeys()) {
            if ("level".equals(p.getName()) && p.getValueClass() == Integer.class) return (IProperty<Integer>) p;
        }
        return null;
    }

    private static IBlockState withInt(IBlockState state, IProperty<Integer> property, int value) {
        return state.withProperty(property, value);
    }

    private static final class EmptyFluidState extends FluidState {
        EmptyFluidState() {
            super(null, null);
            this.fluidHeight = 0.0F;
        }

        @Override
        public IBlockState getState() {
            return dev.modding.legacyconnector.v1_12_2.bridge.Vanilla1122.airState();
        }

        @Override
        public int serialize() {
            return -1;
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        @Override
        public int getLevel() {
            throw new UnsupportedOperationException("Cannot get level from empty FluidState!");
        }

        @Override
        public int getDensityDir() {
            throw new UnsupportedOperationException("Cannot get densityDir from empty FluidState!");
        }

        @Override
        public float getQuantaFraction() {
            throw new UnsupportedOperationException("Cannot get quantaFraction from empty FluidState!");
        }

        @Override
        public int getQuantaPerBlock() {
            throw new UnsupportedOperationException("Cannot get quantaPerBlock from empty FluidState!");
        }

        @Override
        public float getQuantaPerBlockFloat() {
            throw new UnsupportedOperationException("Cannot get quantaPerBlockFloat from empty FluidState!");
        }

        @Override
        public FluidState withLevel(int level) {
            throw new UnsupportedOperationException("Cannot apply level to empty FluidState!");
        }

        @Override
        public AxisAlignedBB getFluidBox(IBlockAccess access, BlockPos pos) {
            throw new UnsupportedOperationException("Cannot get box from empty FluidState!");
        }
    }
}

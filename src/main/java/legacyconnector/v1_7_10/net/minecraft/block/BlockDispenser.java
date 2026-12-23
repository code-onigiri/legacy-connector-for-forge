package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.util.IRegistry;
import legacyconnector.v1_7_10.net.minecraft.util.RegistryDefaulted;

/**
 * The 1.7.10 dispenser: the shell plus the behaviour registry mods add their item behaviours to. Unregistered items
 * answer the default behaviour object (the synthesized {@code BehaviorDefaultDispenseItem}), as in vanilla, so
 * {@code getObject(...).getClass()} checks work. Registered behaviours also become modern dispenser behaviours.
 */
public class BlockDispenser extends legacyconnector.v1_7_10.net.minecraft.block.BlockContainer {
    /** Behaviours mods register are handed to the modern dispenser as well. */
    public static final IRegistry dispenseBehaviorRegistry = new RegistryDefaulted(defaultBehavior()) {
        @Override
        public void putObject(Object key, Object value) {
            super.putObject(key, value);
            dev.modding.legacyconnector.v1_7_10.bridge.DispenserBridge.register(key, value);
        }
    };

    private static Object defaultBehavior() {
        for (String prefix : dev.modding.legacyconnector.compat.jdk.LegacyPrefixes.API_1710) {
            try {
                return Class.forName(prefix + "net.minecraft.dispenser.BehaviorDefaultDispenseItem").getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException | LinkageError e) {
                // try the next package
            }
        }
        return new Object();
    }

    public BlockDispenser(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockDispenser(legacyconnector.v1_7_10.net.minecraft.block.material.Material material) {
        super(material);
    }

    public BlockDispenser() {
        this(legacyconnector.v1_7_10.net.minecraft.block.material.Material.rock);
    }

    /** The direction a dispenser (metadata) faces. */
    public static legacyconnector.v1_7_10.net.minecraft.util.EnumFacing getFacing(int metadata) {
        return legacyconnector.v1_7_10.net.minecraft.util.EnumFacing.getFront(metadata & 7);
    }

    /** The point just in front of the dispenser where items leave it. */
    public static legacyconnector.v1_7_10.net.minecraft.dispenser.IPosition getIPositionFromBlockSource(legacyconnector.v1_7_10.net.minecraft.dispenser.IBlockSource source) {
        var facing = getFacing(source.getBlockMetadata());
        return new legacyconnector.v1_7_10.net.minecraft.dispenser.PositionImpl(source.getX() + 0.7D * facing.getFrontOffsetX(),
                source.getY() + 0.7D * facing.getFrontOffsetY(), source.getZ() + 0.7D * facing.getFrontOffsetZ());
    }

    public static legacyconnector.v1_7_10.net.minecraft.util.EnumFacing getFacingDirection(int meta) {
        return legacyconnector.v1_7_10.net.minecraft.util.EnumFacing.getFront(meta & 7);
    }

    /** Faces away from a solid neighbour (south without one), whatever metadata the block was written with. The game's own blocks: World.setBlock. */
    @Override
    public void onBlockAdded(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        super.onBlockAdded(world, x, y, z);
        if (world.isRemote || mcc$vanilla != null) return;
        var facing = dev.modding.legacyconnector.core.LegacyFrontFacing.fromWalls(side ->
                world.getBlock(x + side.getStepX(), y, z + side.getStepZ()).mcc$turnsFronts());
        world.setBlockMetadataWithNotify(x, y, z, facing.get3DDataValue(), 2);
    }

    /** Turns the front to the placer and hands a renamed item's name to the tile entity. */
    @Override
    public void onBlockPlacedBy(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase placer, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack) {
        world.setBlockMetadataWithNotify(x, y, z, BlockPistonBase.determineOrientation(world, x, y, z, placer), 2);
        if (stack != null && stack.hasDisplayName()
                && world.getTileEntity(x, y, z) instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityDispenser tile) tile.func_146018_a(stack.getDisplayName());
    }
}

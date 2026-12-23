package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.world.World;
import dev.modding.legacyconnector.v1_7_10.bridge.VanillaOps;

/**
 * The furnace. 1.7.10 swapped {@code furnace} and {@code lit_furnace} while it burned; the modern furnace (and smoker, blast
 * furnace) has a {@code lit} property instead, which {@link #updateFurnaceBlockState} sets.
 */
public class BlockFurnace extends BlockContainer {
    /** {@code field_149932_b}: this is the burning furnace block. */
    protected final boolean isBurning;
    /** {@code field_149934_M}: set while the block is being swapped, so the tile entity is kept. */
    public static boolean field_149934_M;

    public BlockFurnace(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
        this.isBurning = "minecraft:lit_furnace".equals(info.legacyName());
    }

    protected BlockFurnace(boolean burning) {
        super(legacyconnector.v1_7_10.net.minecraft.block.material.Material.rock);
        this.isBurning = burning;
    }

    /** Lights or puts out the furnace at the position, keeping its contents and facing. */
    public static void updateFurnaceBlockState(boolean burning, World world, int x, int y, int z) {
        var level = VanillaOps.live(world);
        if (level == null) return;
        var pos = VanillaOps.pos(x, y, z);
        var state = level.getBlockState(pos);
        var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        if (state.hasProperty(lit) && state.getValue(lit) != burning) level.setBlock(pos, state.setValue(lit, burning), 3);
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
        world.setBlockMetadataWithNotify(x, y, z, new int[] {2, 5, 3, 4}[(int) Math.floor(legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$rotationYaw(placer) * 4.0F / 360.0F + 0.5D) & 3], 2);
        if (stack != null && stack.hasDisplayName()
                && world.getTileEntity(x, y, z) instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityFurnace tile) tile.func_145951_a(stack.getDisplayName());
    }
}

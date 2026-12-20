package legacyconnector.v1_7_10.net.minecraft.block;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.block.material.Material;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB;
import legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** A fence: connects to other fences, fence gates and solid blocks. Mods subclass it for their own fences and walls. */
public class BlockFence extends Block {
    public BlockFence(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockFence(Material material) {
        super(material);
    }

    /** The texture the constructor named (1.7.10's {@code field_149827_a}), registered as the fence's icon. */
    private String field_149827_a;

    /** 1.7.10: a fence of {@code texture} (a mod's own fences name their planks or bricks here), in the decorations tab. */
    public BlockFence(String texture, Material material) {
        this(material);
        this.field_149827_a = texture;
        setCreativeTab(legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs.tabDecorations);
    }

    /**
     * 1.7.10 registered the constructor's texture; without it a mod fence that keeps this method (Alfheim's dreamwood, Eternal Frost's
     * snowbark, HEE's ravaged brick fences) had no icon and was drawn with the neutral planks and a missing-texture post.
     */
    @Override
    public void registerBlockIcons(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister register) {
        if (mcc$vanilla == null && field_149827_a != null) {
            this.blockIcon = register.registerIcon(field_149827_a);
            return;
        }
        super.registerBlockIcons(register);
    }

    public boolean canConnectFenceTo(IBlockAccess world, int x, int y, int z) {
        Block other = world.getBlock(x, y, z);
        return other instanceof BlockFence || other instanceof BlockFenceGate || other.isOpaqueCube();
    }

    /*
     * 1.7.10's fence shape. A mod fence that extends this class (wood and wall fences of many mods) kept it from the base class and had a full-cube
     * hitbox and outline without it. Vanilla fences are views of the modern fence and keep its own shape.
     */

    @Override
    public boolean isOpaqueCube() {
        return mcc$vanilla == null ? false : super.isOpaqueCube();
    }

    @Override
    public boolean renderAsNormalBlock() {
        return mcc$vanilla == null ? false : super.renderAsNormalBlock();
    }

    @Override
    public boolean getBlocksMovement(IBlockAccess world, int x, int y, int z) {
        return mcc$vanilla == null ? false : super.getBlocksMovement(world, x, y, z);
    }

    @Override
    public int getRenderType() {
        return mcc$vanilla == null ? 11 : super.getRenderType();
    }

    @Override
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        return mcc$vanilla == null || super.shouldSideBeRendered(world, x, y, z, side);
    }

    /** A post with a bar towards each connected side, 1.5 blocks high so nothing jumps over it (1.7.10: one box per axis). */
    @Override
    public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB mask, List list, Entity entity) {
        if (mcc$vanilla != null) {
            super.addCollisionBoxesToList(world, x, y, z, mask, list, entity);
            return;
        }
        boolean north = canConnectFenceTo(world, x, y, z - 1);
        boolean south = canConnectFenceTo(world, x, y, z + 1);
        boolean west = canConnectFenceTo(world, x - 1, y, z);
        boolean east = canConnectFenceTo(world, x + 1, y, z);
        if (north || south) mcc$addBox(x + 0.375D, z + (north ? 0.0D : 0.375D), x + 0.625D, z + (south ? 1.0D : 0.625D), y, mask, list);
        if (west || east || !north && !south) mcc$addBox(x + (west ? 0.0D : 0.375D), z + 0.375D, x + (east ? 1.0D : 0.625D), z + 0.625D, y, mask, list);
        setBlockBoundsBasedOnState(world, x, y, z);
    }

    private static void mcc$addBox(double minX, double minZ, double maxX, double maxZ, int y, AxisAlignedBB mask, List list) {
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(minX, y, minZ, maxX, y + 1.5D, maxZ);
        if (mask.intersectsWith(box)) list.add(box);
    }

    /** The outline: the post stretched to each connected side, one block high. */
    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        if (mcc$vanilla != null) {
            super.setBlockBoundsBasedOnState(world, x, y, z);
            return;
        }
        setBlockBounds(canConnectFenceTo(world, x - 1, y, z) ? 0.0F : 0.375F, 0.0F, canConnectFenceTo(world, x, y, z - 1) ? 0.0F : 0.375F,
                canConnectFenceTo(world, x + 1, y, z) ? 1.0F : 0.625F, 1.0F, canConnectFenceTo(world, x, y, z + 1) ? 1.0F : 0.625F);
    }

    /** One box, for code that asks for a single collision box: the outline, 1.5 blocks high. */
    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        if (mcc$vanilla != null) return super.getCollisionBoundingBoxFromPool(world, x, y, z);
        setBlockBoundsBasedOnState(world, x, y, z);
        return AxisAlignedBB.getBoundingBox(x + minX, y, z + minZ, x + maxX, y + 1.5D, z + maxZ);
    }

    public static boolean func_149825_a(Block block) {
        return block instanceof BlockFence;
    }

    /** Whether the block is a fence (pressure plates and landmines may stand on fences). */
    public static boolean isFence(Block block) {
        return block instanceof BlockFence;
    }
}

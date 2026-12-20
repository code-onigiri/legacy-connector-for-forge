package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection;
import legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType;
import legacyconnector.v1_7_10.net.minecraftforge.common.IPlantable;

/** A food that is also a seed (carrots, potatoes): planted on the soil it grows the crop block. */
public class ItemSeedFood extends ItemFood implements IPlantable {
    private final Block crop;
    private final Block soil;

    public ItemSeedFood(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
        this.crop = null;
        this.soil = null;
    }

    public ItemSeedFood(int heal, float saturation, Block crop, Block soil) {
        super(heal, saturation, false);
        this.crop = crop;
        this.soil = soil;
    }

    /** Vanilla 1.7.10: plants the crop on the top face of soil that sustains it, consuming one item. */
    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        if (side != 1 || crop == null) return false;
        if (!player.canPlayerEdit(x, y, z, side, stack) || !player.canPlayerEdit(x, y + 1, z, side, stack)) return false;
        Block ground = world.getBlock(x, y, z);
        if (ground == null || !ground.canSustainPlant(world, x, y, z, ForgeDirection.UP, this) || !world.isAirBlock(x, y + 1, z)) return false;
        world.setBlock(x, y + 1, z, crop);
        stack.mcc$setCount(stack.mcc$count() - 1);
        return true;
    }

    @Override
    public EnumPlantType getPlantType(IBlockAccess world, int x, int y, int z) {
        return EnumPlantType.Crop;
    }

    @Override
    public Block getPlant(IBlockAccess world, int x, int y, int z) {
        return crop;
    }

    @Override
    public int getPlantMetadata(IBlockAccess world, int x, int y, int z) {
        return 0;
    }
}

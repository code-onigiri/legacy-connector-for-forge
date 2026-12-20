package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.item.Item;

/** 1.7.10's potatoes: a crop whose seed and crop are both the potato; a ripe one sometimes drops a poisonous potato. */
public class BlockPotato extends BlockCrops {
    public BlockPotato(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    public BlockPotato() {
        super();
    }

    @Override
    protected Item getSeed() {
        return Items.potato;
    }

    @Override
    protected Item getCrop() {
        return Items.potato;
    }

    @Override
    public void dropBlockAsItemWithChance(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, int meta, float chance, int fortune) {
        super.dropBlockAsItemWithChance(world, x, y, z, meta, chance, fortune);
        if (!world.isRemote && meta >= 7 && world.rand.nextInt(50) == 0) {
            dropBlockAsItem(world, x, y, z, new legacyconnector.v1_7_10.net.minecraft.item.ItemStack(Items.poisonous_potato));
        }
    }
}

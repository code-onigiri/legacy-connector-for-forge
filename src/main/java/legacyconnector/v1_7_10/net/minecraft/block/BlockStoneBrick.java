package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.block.material.Material;
import legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs;

/** 1.7.10's stone bricks: plain, mossy, cracked and chiseled by metadata; each drops itself with its own metadata. */
public class BlockStoneBrick extends Block {
    /** The variant names (unlocalized-name suffixes). */
    public static final String[] field_150142_a = new String[] {"default", "mossy", "cracked", "chiseled"};
    /** The texture suffixes of the variants. */
    public static final String[] field_150141_b = new String[] {null, "mossy", "cracked", "carved"};

    public BlockStoneBrick(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    public BlockStoneBrick() {
        super(Material.rock);
        setCreativeTab(CreativeTabs.tabBlock);
    }

    @Override
    public int damageDropped(int meta) {
        return meta;
    }
}

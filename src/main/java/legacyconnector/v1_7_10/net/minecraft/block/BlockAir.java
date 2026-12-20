package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.block.material.Material;

/** Air: the block of empty space. */
public class BlockAir extends Block {
    public BlockAir(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockAir() {
        super(Material.air);
    }

    /** 1.7.10: ray traces never hit air. */
    @Override
    public boolean canCollideCheck(int meta, boolean includeLiquid) {
        return false;
    }
}

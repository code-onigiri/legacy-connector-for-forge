package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The snow layer item (1.7.10 class): the damage is the layer count it places. */
public class ItemSnow extends ItemBlockWithMetadata {
    public ItemSnow(Block block, Block iconBlock) {
        super(block, iconBlock);
    }

    /** The vanilla snow layer's item. */
    public ItemSnow(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block) {
        super(info, block);
    }
}

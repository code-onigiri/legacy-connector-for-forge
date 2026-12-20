package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The item of two-block plants (1.7.10 class: sunflower, lilac, tall grass, large fern, rose bush, peony), named per subtype. */
public class ItemDoublePlant extends ItemMultiTexture {
    public ItemDoublePlant(Block block, Block iconBlock, String[] names) {
        super(block, iconBlock, names);
    }

    /** The vanilla double plant's item. */
    public ItemDoublePlant(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block, String[] names) {
        super(info, block, names);
    }
}

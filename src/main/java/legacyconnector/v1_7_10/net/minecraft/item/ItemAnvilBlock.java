package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The item form of an anvil: the damage value picks how damaged the placed anvil is (stored in the high bits of the metadata). */
public class ItemAnvilBlock extends ItemMultiTexture {
    private static final String[] MCC$NAMES = {"intact", "slightlyDamaged", "veryDamaged"};
    public ItemAnvilBlock(Block block) {
        super(block, block, MCC$NAMES);
    }

    /** The vanilla anvil's item, as 1.7.10 classed it. */
    public ItemAnvilBlock(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block) {
        super(info, block, MCC$NAMES);
    }

    @Override
    public int getMetadata(int damage) {
        return damage << 2;
    }
}

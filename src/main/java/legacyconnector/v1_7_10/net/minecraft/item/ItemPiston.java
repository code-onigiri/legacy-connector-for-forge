package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The piston item (1.7.10 class): placed with metadata 7, which the piston turns to face the player. */
public class ItemPiston extends ItemBlock {
    public ItemPiston(Block block) {
        super(block);
    }

    /** The vanilla piston's item. */
    public ItemPiston(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block) {
        super(info, block);
    }

    @Override
    public int getMetadata(int damage) {
        return 7;
    }
}

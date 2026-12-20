package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The item of wool (a block whose metadata is the dye colour). */
public class ItemCloth extends ItemBlock {
    /** The item of a vanilla colored block (wool, carpet, stained clay and glass), as 1.7.10 classed it. */
    public ItemCloth(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block) {
        super(info, block);
    }

    public ItemCloth(Block block) {
        super(block);
        setMaxDamage(0);
        setHasSubtypes(true);
    }

    @Override
    public int getMetadata(int damage) {
        return damage;
    }
}

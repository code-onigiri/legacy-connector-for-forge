package legacyconnector.v1_7_10.net.minecraft.block;

import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.item.Item;

/** 1.7.10's carrots: a crop whose seed and crop are both the carrot. */
public class BlockCarrot extends BlockCrops {
    public BlockCarrot(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    public BlockCarrot() {
        super();
    }

    @Override
    protected Item getSeed() {
        return Items.carrot;
    }

    @Override
    protected Item getCrop() {
        return Items.carrot;
    }
}

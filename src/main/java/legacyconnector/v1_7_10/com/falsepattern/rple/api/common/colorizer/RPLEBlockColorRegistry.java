package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.colorizer;

public interface RPLEBlockColorRegistry {
    RPLEBlockColorizer colorizeBlock(legacyconnector.v1_7_10.net.minecraft.block.Block block);

    RPLEBlockColorizer colorizeBlock(legacyconnector.v1_7_10.net.minecraft.block.Block block, int blockMeta);

    /** {@code Mod:block} or {@code Mod:block:meta}. */
    RPLEBlockColorizer colorizeBlock(String blockID);
}

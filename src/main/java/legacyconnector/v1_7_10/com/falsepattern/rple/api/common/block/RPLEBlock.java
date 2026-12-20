package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block;

/** The colors of any block: configured (registered or from the color files), the block's own, or derived from its vanilla light. */
public interface RPLEBlock {
    static RPLEBlock of(legacyconnector.v1_7_10.net.minecraft.block.Block block) {
        return dev.modding.legacyconnector.compat.rple.HostedRple.block(block);
    }

    short rple$getRawBrightnessColor();
    short rple$getRawBrightnessColor(int blockMeta);
    short rple$getRawBrightnessColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getRawOpacityColor();
    short rple$getRawOpacityColor(int blockMeta);
    short rple$getRawOpacityColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getBrightnessColor();
    short rple$getBrightnessColor(int blockMeta);
    short rple$getBrightnessColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getTranslucencyColor();
    short rple$getTranslucencyColor(int blockMeta);
    short rple$getTranslucencyColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getFallbackBrightnessColor();
    short rple$getFallbackBrightnessColor(int blockMeta);
    short rple$getFallbackBrightnessColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getFallbackTranslucencyColor();
    short rple$getFallbackTranslucencyColor(int blockMeta);
    short rple$getFallbackTranslucencyColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);

    short rple$getConfiguredBrightnessColor();
    short rple$getConfiguredBrightnessColor(int blockMeta);
    short rple$getConfiguredTranslucencyColor();
    short rple$getConfiguredTranslucencyColor(int blockMeta);
}

package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block;

/** Implemented by blocks that work out their own brightness color; -1 hands the decision back. */
public interface RPLECustomBlockBrightness {
    short rple$getCustomBrightnessColor();

    short rple$getCustomBrightnessColor(int blockMeta);

    short rple$getCustomBrightnessColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);
}

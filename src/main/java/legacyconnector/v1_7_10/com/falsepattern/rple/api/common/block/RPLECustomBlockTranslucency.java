package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.block;

/** Implemented by blocks that work out their own translucency color; -1 hands the decision back. */
public interface RPLECustomBlockTranslucency {
    short rple$getCustomTranslucencyColor();

    short rple$getCustomTranslucencyColor(int blockMeta);

    short rple$getCustomTranslucencyColor(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int blockMeta, int posX, int posY, int posZ);
}

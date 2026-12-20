// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.arboriculture;

import java.util.Locale;
import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;

public enum EnumWoodType {
    LARCH, TEAK, ACACIA, LIME, CHESTNUT, WENGE, BAOBAB, SEQUOIA(4.0f), KAPOK, EBONY, MAHOGANY, BALSA, WILLOW, WALNUT, GREENHEART(7.5f), CHERRY,
    MAHOE, POPLAR, PALM, PAPAYA, PINE(3.0f), PLUM, MAPLE, CITRUS, GIGANTEUM, IPE, PADAUK, COCOBOLO, ZEBRAWOOD;

    public static final float DEFAULT_HARDNESS = 2.0f;
    public static final EnumWoodType[] VALUES = values();
    private final float hardness;

    EnumWoodType() {
        this(DEFAULT_HARDNESS);
    }

    EnumWoodType(float hardness) {
        this.hardness = hardness;
    }

    public float getHardness() {
        return hardness;
    }

    public void saveToCompound(NBTTagCompound compound) {
        compound.setInteger("WoodType", ordinal());
    }

    public static EnumWoodType getFromCompound(NBTTagCompound compound) {
        if (compound != null) {
            int ordinal = compound.getInteger("WoodType");
            if (ordinal >= 0 && ordinal < VALUES.length) return VALUES[ordinal];
        }
        return LARCH;
    }

    public static EnumWoodType getRandom(Random random) {
        return VALUES[random.nextInt(VALUES.length)];
    }

    @Override
    public String toString() {
        return super.toString().toLowerCase(Locale.ENGLISH);
    }
}

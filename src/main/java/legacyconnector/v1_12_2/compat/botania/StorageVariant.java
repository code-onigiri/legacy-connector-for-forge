package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.util.IStringSerializable;

/** 1.12.2's block variants, in the order of 1.7.10's metadata. */
public enum StorageVariant implements IStringSerializable {
    MANASTEEL, TERRASTEEL, ELEMENTIUM, MANA_DIAMOND, DRAGONSTONE;

    @Override
    public String getName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

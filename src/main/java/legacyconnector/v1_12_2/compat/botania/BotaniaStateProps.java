package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyBool;
import legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyEnum;
import legacyconnector.v1_12_2.net.minecraft.item.EnumDyeColor;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.IStringSerializable;
import dev.modding.legacyconnector.v1_12_2.bridge.MetaProperty1122;

/** 1.12.2's block properties: on the hosted 1.7.10 blocks a variant is their metadata; an add-on's own blocks use them as ordinary properties. */
public final class BotaniaStateProps {
    public static final PropertyEnum<EnumDyeColor> COLOR = new Meta<>("color", EnumDyeColor.class);
    public static final PropertyEnum<EnumFacing> CARDINALS = PropertyEnum.create("facing", EnumFacing.class, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST);
    public static final PropertyEnum<EnumFacing> FACING = PropertyEnum.create("facing", EnumFacing.class);
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    public static final PropertyEnum<AltGrassVariant> ALTGRASS_VARIANT = new Meta<>("variant", AltGrassVariant.class);
    public static final PropertyEnum<CrateVariant> CRATE_VARIANT = new Meta<>("variant", CrateVariant.class);
    public static final PropertyEnum<PoolVariant> POOL_VARIANT = new Meta<>("variant", PoolVariant.class);
    public static final PropertyEnum<PylonVariant> PYLON_VARIANT = new Meta<>("variant", PylonVariant.class);
    public static final PropertyEnum<StorageVariant> STORAGE_VARIANT = new Meta<>("variant", StorageVariant.class);

    private BotaniaStateProps() {}

    /** An enum whose ordinals are the metadata. */
    private static final class Meta<T extends Enum<T> & IStringSerializable> extends PropertyEnum<T> implements MetaProperty1122 {
        private final T[] values;

        Meta(String name, Class<T> type) {
            super(name, type, java.util.List.of(type.getEnumConstants()));
            values = type.getEnumConstants();
        }

        @Override
        public int mcc$metaOf(Object value) {
            return ((Enum<?>) value).ordinal();
        }

        @Override
        public Comparable<?> mcc$valueOf(int meta) {
            return values[meta >= 0 && meta < values.length ? meta : 0];
        }
    }
}

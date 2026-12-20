package dev.modding.legacyconnector.v1_12_2.bridge;

/**
 * A block property whose values are another version's metadata: {@code state.withProperty(VARIANT, GAIA)} on the 1.12.2 stand-in of a 1.7.10
 * mod's block means that block's metadata 2. The stand-in itself has only its {@code meta} property.
 */
public interface MetaProperty1122 {
    /** The metadata of one of the property's values. */
    int mcc$metaOf(Object value);

    /** The value of a metadata. */
    Comparable<?> mcc$valueOf(int meta);
}

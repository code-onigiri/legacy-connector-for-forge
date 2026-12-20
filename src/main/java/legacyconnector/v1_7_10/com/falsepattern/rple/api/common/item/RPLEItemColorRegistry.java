package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item;

public interface RPLEItemColorRegistry {
    /** Functions are asked in the order of {@code sortingIndex}, lowest first; the first answer counts. */
    void registerItemColorCallback(ItemColorizerFunction callback, int sortingIndex);
}

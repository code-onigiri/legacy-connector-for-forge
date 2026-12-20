package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity;

public interface RPLEEntityColorRegistry {
    /** Functions are asked in the order of {@code sortingIndex}, lowest first; the first answer counts. */
    void registerEntityColorCallback(EntityColorizerFunction callback, int sortingIndex);
}

package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity;

@FunctionalInterface
public interface EntityColorizerFunction {
    /** {@code 0xRGB}, or -1 for no answer. */
    short get(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity);
}

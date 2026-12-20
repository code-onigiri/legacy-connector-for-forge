package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item;

@FunctionalInterface
public interface ItemColorizerFunction {
    /** {@code 0xRGB}, or -1 for no answer. */
    short get(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack);
}

package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.item;

/** Implemented by items whose stacks give off colored light: {@code 0xRGB}, or -1 to leave it to the registered functions. */
public interface RPLECustomItemBrightness {
    short rple$getCustomBrightnessColor(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack);
}

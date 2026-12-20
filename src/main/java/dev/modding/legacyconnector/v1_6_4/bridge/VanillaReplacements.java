package dev.modding.legacyconnector.v1_6_4.bridge;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public final class VanillaReplacements {
    private VanillaReplacements() {}
    public static ItemStack held(ItemStack stack) { return stack; }
}

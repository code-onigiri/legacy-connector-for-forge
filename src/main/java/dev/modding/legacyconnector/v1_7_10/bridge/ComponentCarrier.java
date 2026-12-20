package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * On Minecraft 1.20.1, all item stack data (enchantments, potions, display name/lore, written books,
 * foreign mod data, etc.) is already stored directly in {@link ItemStack#getTag()}, so no separate
 * DataComponentPatch carrier is needed.
 */
public final class ComponentCarrier {
    public static final String KEY = "mcc:components";

    private ComponentCarrier() {}

    /** Always {@code null} on 1.20.1 because all stack metadata lives in the NBT tag directly. */
    public static Object extra(ItemStack stack) {
        return null;
    }

    public static Tag encode(Object patch) {
        return null;
    }

    public static void apply(ItemStack stack, Tag encoded) {
        // No-op on 1.20.1: NBT tags carry all item data directly.
    }
}

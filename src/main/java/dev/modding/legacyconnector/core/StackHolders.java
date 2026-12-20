package dev.modding.legacyconnector.core;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import java.util.function.Function;

/**
 * In Minecraft 1.20.1, enchantments are stored as plain registry IDs in {@link ItemStack} NBT
 * rather than registry-bound 1.21 DataComponent holders, so cross-registry holder mismatches
 * do not occur. Kept as a lightweight no-op compatibility facade for shared core callers.
 */
public final class StackHolders {
    private StackHolders() {}

    public static boolean repair(ItemStack stack, HolderLookup.Provider provider) {
        return false;
    }

    public static boolean repair(ItemStack stack, HolderLookup.Provider provider, boolean force) {
        return false;
    }

    public static ItemStack forEncoding(ItemStack stack, HolderLookup.Provider provider) {
        return stack;
    }

    public static boolean clearEncoderCache() {
        return true;
    }

    public static Tag recover(ItemStack stack, HolderLookup.Provider provider, RuntimeException failure,
            Function<ItemStack, Tag> save) {
        return save.apply(stack);
    }
}

package dev.modding.legacyconnector.v1_12_2.bridge;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;

/** Client-only helpers of {@link Stacks1122} (kept apart so a server never loads client classes). */
final class StacksClient1122 {
    private StacksClient1122() {}

    static HolderLookup.Provider registries() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.level != null ? mc.level.registryAccess() : null;
    }
}

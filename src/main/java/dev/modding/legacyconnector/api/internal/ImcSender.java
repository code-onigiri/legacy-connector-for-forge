package dev.modding.legacyconnector.api.internal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.api.LegacyImc;
import dev.modding.legacyconnector.core.crossversion.CrossImc;

/** The {@link LegacyImc} handed to addons: queues into the target version's FMLInterModComms through {@link CrossImc}. Valid until {@link #close()}. */
final class ImcSender implements LegacyImc {
    static final String SENDER = "legacyconnector";
    private volatile boolean open = true;

    void close() {
        open = false;
    }

    @Override
    public boolean send(String targetLegacyModId, String key, String stringValue) {
        return open && stringValue != null && CrossImc.deliverFromAddon(targetLegacyModId, key, stringValue, SENDER);
    }

    @Override
    public boolean send(String targetLegacyModId, String key, CompoundTag nbt) {
        return open && nbt != null && CrossImc.deliverFromAddon(targetLegacyModId, key, nbt.copy(), SENDER);
    }

    @Override
    public boolean send(String targetLegacyModId, String key, ItemStack stack) {
        return open && stack != null && !stack.isEmpty() && CrossImc.deliverFromAddon(targetLegacyModId, key, stack.copy(), SENDER);
    }
}

package dev.modding.legacyconnector.core;

import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Configuration packet size diagnostic (1.20.2+ configuration phase only; no-op on Minecraft 1.20.1).
 */
public final class ConfigPacketSizes {
    private ConfigPacketSizes() {}

    public static void register(IEventBus game) {
        // Minecraft 1.20.1 synchronizes registries in the login/play handshake without a separate configuration phase.
    }
}

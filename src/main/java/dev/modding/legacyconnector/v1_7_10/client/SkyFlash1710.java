package dev.modding.legacyconnector.v1_7_10.client;

/** The lightning flash of a client level (its getter is the client's only). */
public final class SkyFlash1710 {
    private SkyFlash1710() {}

    public static int get(net.minecraft.world.level.Level level) {
        return level instanceof net.minecraft.client.multiplayer.ClientLevel client ? client.getSkyFlashTime() : 0;
    }
}

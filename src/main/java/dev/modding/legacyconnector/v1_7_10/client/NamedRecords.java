package dev.modding.legacyconnector.v1_7_10.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.v1_7_10.bridge.SoundBridge;

/** {@code World.playRecord(name, x, y, z)} with the name of a sound that is no disc: played at the position until another one or null replaces it. */
public final class NamedRecords {
    private static final Map<BlockPos, SoundInstance> PLAYING = new HashMap<>();

    private NamedRecords() {}

    /** Starts the sound at the position; null only stops the one playing there. */
    public static void play(String name, int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        if (!mc.isSameThread()) {
            mc.execute(() -> play(name, x, y, z));
            return;
        }
        BlockPos at = new BlockPos(x, y, z);
        SoundInstance old = PLAYING.remove(at);
        if (old != null) mc.getSoundManager().stop(old);
        PLAYING.values().removeIf(s -> !mc.getSoundManager().isActive(s));
        var sound = name == null ? null : SoundBridge.sound(name);
        if (sound == null) return;
        SoundInstance instance = SimpleSoundInstance.forRecord(sound, Vec3.atCenterOf(at));
        PLAYING.put(at, instance);
        mc.getSoundManager().play(instance);
    }
}

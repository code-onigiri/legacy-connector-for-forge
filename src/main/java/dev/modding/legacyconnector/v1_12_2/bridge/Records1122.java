package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.item.ItemRecord;
import net.minecraft.resources.ResourceLocation;

/** 1.12.2 mod music discs on Forge 1.20.1 (no JukeboxSong data registry). */
public final class Records1122 {
    private Records1122() {}

    public static ResourceLocation songKey(Object item) {
        if (!(item instanceof ItemRecord disc)) return null;
        var sound = disc.getSound();
        if (sound == null) return null;
        var event = sound.mcc$event();
        return event == null ? null : event.getLocation();
    }

    public static int songId(net.minecraft.world.level.LevelAccessor level, int legacyItemId) {
        if (level == null) return -1;
        try {
            var item = legacyconnector.v1_12_2.net.minecraft.item.Item.getItemById(legacyItemId);
            if (!(item instanceof ItemRecord)) return -1;
            var stack = Stacks1122.toModern(new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(item));
            return stack.isEmpty() ? -1 : net.minecraft.world.item.Item.getId(stack.getItem());
        } catch (RuntimeException | LinkageError e) {
            return -1;
        }
    }

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        // 1.20.1 music discs do not use jukebox_song data files.
    }
}

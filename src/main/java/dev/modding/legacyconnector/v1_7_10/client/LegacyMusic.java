package dev.modding.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.audio.MusicTicker;
import net.minecraftforge.event.TickEvent;
import org.slf4j.LoggerFactory;

/**
 * Ticks a mod's own {@code Minecraft.mcMusicTicker} (Galacticraft and GalaxySpace replace it to play space music).
 */
public final class LegacyMusic {
    private static boolean failed;

    private LegacyMusic() {}

    public static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(LegacyMusic::onTick);
    }

    private static MusicTicker replaced() {
        MusicTicker ticker = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().mcMusicTicker;
        return ticker == null || ticker.getClass() == MusicTicker.class || failed ? null : ticker;
    }

    private static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MusicTicker ticker = replaced();
        if (ticker == null) return;
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc != null && mc.getMusicManager() != null) mc.getMusicManager().stopPlaying();
            ticker.update();
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("LegacyConnector/Sound").warn("The legacy music ticker {} failed; vanilla music plays again: {}",
                    ticker.getClass().getName(), e.toString());
        }
    }
}

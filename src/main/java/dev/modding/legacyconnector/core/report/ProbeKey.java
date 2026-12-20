package dev.modding.legacyconnector.core.report;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

/**
 * Client only: the key binding (default F7, under the Misc category, rebindable) that runs {@code /legacyconnector probe} and saves a
 * screenshot of the frame ({@code screenshots/legacyconnector-probe-<time>.png}). The screenshot is not part of the
 * bundle zip (the zip holds text only): attach it to the issue by hand.
 */
public final class ProbeKey {
    private static final KeyMapping KEY = new KeyMapping("key.legacyconnector.probe", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.misc");

    private ProbeKey() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            while (KEY.consumeClick()) press();
        });
    }

    private static void press() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        try {
            Path logs = FMLPaths.GAMEDIR.get().resolve("logs");
            Files.createDirectories(logs);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            net.minecraft.client.Screenshot.grab(FMLPaths.GAMEDIR.get().toFile(), "legacyconnector-probe-" + stamp + ".png", mc.getMainRenderTarget(), msg -> { });
            mc.player.connection.sendCommand("legacyconnector probe");
            mc.player.displayClientMessage(Component.literal("Legacy Connector probe: screenshot saved to screenshots/legacyconnector-probe-" + stamp + ".png"), false);
        } catch (java.io.IOException | RuntimeException e) {
            mc.player.displayClientMessage(Component.literal("Legacy Connector probe failed: " + e), false);
        }
    }
}

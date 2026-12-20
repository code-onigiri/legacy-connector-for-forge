package dev.modding.legacyconnector.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * Resource reloads that legacy mods ask for ({@code Minecraft.refreshResources}, {@code scheduleResourcesRefresh},
 * {@code FMLClientHandler.refreshResources}), for every legacy version.
 *
 * <p>Legacy mods call these from anywhere: mod construction, server start, world load, a command. A modern resource reload
 * started while the integrated server is still starting puts a loading overlay over the world-loading screen, and
 * {@code Minecraft.doWorldLoad} waits until no overlay is up; a pack that asked for one there sat on the loading screen
 * forever. Every request is also a full reload of every resource pack, which costs seconds per request in a big pack.
 *
 * <p>So requests are merged into one reload, which starts at the end of a client tick once nothing is loading: no
 * overlay (a reload already running covers the request), no world being joined. A world load must never overlap a reload:
 * {@code Minecraft.doWorldLoad} ticks without running the render-thread tasks a reload finishes with, so both wait forever.
 * Requests made before the game has finished starting are dropped: the first reload, still to come or running, covers them. Legacy refreshes were not awaited by
 * their callers in a way the modern asynchronous reload could honour anyway.
 */
public final class LegacyResourceRefresh {
    private static volatile boolean pending;
    private static boolean listening;

    private LegacyResourceRefresh() {}

    /** Asks for one resource reload as soon as the client is idle; repeated requests before it starts merge into it. */
    public static void request() {
        Minecraft mc = Minecraft.getInstance();
        // asked while the game is still starting (mod construction, init): the first reload has not finished yet and reads
        // every pack the mod has added by then, so a second full reload would only cost its time again
        if (mc == null || (mc.getOverlay() instanceof net.minecraft.client.gui.screens.LoadingOverlay && mc.screen == null && mc.level == null)) return;
        pending = true;
        mc.execute(LegacyResourceRefresh::listen);
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> tick());
    }

    private static void tick() {
        if (!pending) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null) return;
        if (mc.screen instanceof LevelLoadingScreen || mc.screen instanceof ReceivingLevelScreen) return;
        if (mc.getSingleplayerServer() != null && (!mc.getSingleplayerServer().isReady() || mc.level == null)) return;
        if (mc.getConnection() != null && mc.level == null) return;
        pending = false;
        mc.reloadResourcePacks();
    }
}

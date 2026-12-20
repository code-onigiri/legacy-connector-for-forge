package dev.modding.legacyconnector.v1_7_10.entity;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The world clock of the block and entity self tests: while one of them runs the server is frozen ({@code /tick freeze}) and stepped
 * ({@code /tick step}) by exactly the ticks the tests still need. A lagging server no longer runs catch-up bursts of hundreds of world
 * ticks into the test areas (primed explosives, falling and dropped blocks, mobs' AI all advanced together and the reports varied
 * between runs), and the tests count only ticks the levels really ran: the server's tick events keep coming while the game is frozen.
 */
public final class SelfTestClock {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/SelfTestClock");
    private static final Map<String, Integer> LEFT = new ConcurrentHashMap<>();
    private static volatile boolean registered;
    private static volatile boolean ranThisTick;
    private static long lastGameTime = Long.MIN_VALUE;
    private static boolean frozeIt;
    private static final List<Consumer<MinecraftServer>> ON_RELEASE = new CopyOnWriteArrayList<>();
    private static final List<Consumer<MinecraftServer>> ON_FREEZE = new CopyOnWriteArrayList<>();

    private SelfTestClock() {}

    /** Runs when the tests have had their ticks and the world runs freely again (each time it is unfrozen). */
    public static void whenReleased(Consumer<MinecraftServer> action) {
        ON_RELEASE.add(action);
    }

    /** Runs when a test freezes the world (each time). */
    public static void whenFrozen(Consumer<MinecraftServer> action) {
        ON_FREEZE.add(action);
    }

    /** A test starts and needs this many world ticks: the game is frozen and stepped until every running test has had its ticks. */
    public static synchronized void begin(MinecraftServer server, String test, int ticks) {
        if (!registered) {
            registered = true;
            // before the tests' own listeners, so they read this tick's answer
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (TickEvent.ServerTickEvent e) -> tick(e.getServer()));
        }
        LEFT.put(test, ticks);
        if (!frozeIt) {
            frozeIt = true;
            LOG.info("Self test clock: stepping ticks for the {} test(s) (1.20.1 has no TickRateManager)", LEFT.keySet());
            for (var a : ON_FREEZE) a.accept(server);
        }
        lastGameTime = server.overworld().getGameTime();
        step(server);
    }

    /** A test ended early (the server stops): it needs no more ticks. */
    public static synchronized void end(MinecraftServer server, String test) {
        if (LEFT.remove(test) != null && LEFT.isEmpty()) release(server);
    }

    /** Whether the levels ran a world tick during the current server tick (read from a {@link TickEvent.ServerTickEvent} listener). */
    public static boolean ran() {
        return ranThisTick || !registered || LEFT.isEmpty() && !frozeIt;
    }

    private static synchronized void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        ranThisTick = now != lastGameTime;
        lastGameTime = now;
        if (LEFT.isEmpty()) return;
        if (ranThisTick) LEFT.replaceAll((k, v) -> v - 1);
        LEFT.values().removeIf(v -> v <= 0);
        if (LEFT.isEmpty()) release(server);
    }

    private static void step(MinecraftServer server) {
        // 1.20.1 does not have TickRateManager; ticks advance normally
    }

    private static void release(MinecraftServer server) {
        if (!frozeIt) return;
        frozeIt = false;
        LOG.info("Self test clock: tests finished");
        for (var a : ON_RELEASE) a.accept(server);
    }
}

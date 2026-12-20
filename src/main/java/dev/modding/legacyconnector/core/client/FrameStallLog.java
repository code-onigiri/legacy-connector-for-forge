package dev.modding.legacyconnector.core.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.MinecraftForge;
import dev.modding.legacyconnector.core.flags.Flags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Names the cause of a client freeze in the log. Each frame stamps the time; a daemon thread looks at the stamp ten times a second and,
 * only while a frame is overdue, samples the render thread (and the integrated server thread) until the frame ends. A stall longer than
 * {@code legacyconnector.frameStallMs} (default one second, 0 turns it off) is logged with the stacks seen most. Loading screens and
 * resource reloads are left out: they block the render thread on purpose. Normal frames cost one volatile write.
 */
public final class FrameStallLog {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Stall");
    /** Sampling starts once a frame is this late; short hitches are never sampled. */
    private static final long ARM_NANOS = 250_000_000L;
    private static final int MAX_REPORTS = 30;
    private static final int STACK_DEPTH = 28;

    private static volatile long lastFrame;
    private static volatile boolean inWorld;
    private static volatile Thread renderThread;
    private static final AtomicInteger REPORTS = new AtomicInteger();

    private FrameStallLog() {}

    public static void register() {
        int limit = Flags.FRAME_STALL_MS.getInt(1000);
        if (limit <= 0) return;
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase != TickEvent.Phase.START) return;
            if (renderThread == null) renderThread = Thread.currentThread();
            Minecraft mc = Minecraft.getInstance();
            inWorld = mc.level != null && mc.getOverlay() == null;
            lastFrame = System.nanoTime();
        });
        Thread watcher = new Thread(() -> watch(limit * 1_000_000L), "LegacyConnector frame stall watch");
        watcher.setDaemon(true);
        watcher.setPriority(Thread.MIN_PRIORITY);
        watcher.start();
    }

    private static void watch(long limitNanos) {
        while (REPORTS.get() < MAX_REPORTS) {
            try {
                Thread.sleep(100);
                long frame = lastFrame;
                Thread render = renderThread;
                if (render == null || !inWorld || System.nanoTime() - frame < ARM_NANOS) continue;
                sample(render, frame, limitNanos);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                LOG.debug("Frame stall watch failed", t); // never let the diagnostic take anything down
            }
        }
    }

    private static void sample(Thread render, long frame, long limitNanos) throws InterruptedException {
        Thread server = serverThread();
        Map<String, Integer> renderStacks = new HashMap<>();
        Map<String, Integer> serverStacks = new HashMap<>();
        int samples = 0;
        // until the frame ends (or a minute: a hang is a hang, the stacks so far say why)
        while (lastFrame == frame && System.nanoTime() - frame < 60_000_000_000L) {
            renderStacks.merge(describe(render.getStackTrace()), 1, Integer::sum);
            if (server != null) serverStacks.merge(describe(server.getStackTrace()), 1, Integer::sum);
            samples++;
            Thread.sleep(10);
        }
        long stalled = System.nanoTime() - frame;
        if (stalled < limitNanos || !inWorld || REPORTS.incrementAndGet() > MAX_REPORTS) return;
        StringBuilder out = new StringBuilder();
        out.append("The client froze for ").append(stalled / 1_000_000).append(" ms (").append(samples).append(" samples every 10 ms after the first 250 ms).");
        top(out, "render thread", renderStacks, samples);
        if (server != null) top(out, "server thread", serverStacks, samples);
        LOG.warn(out.toString());
    }

    private static Thread serverThread() {
        for (Thread t : Thread.getAllStackTraces().keySet()) if ("Server thread".equals(t.getName())) return t;
        return null;
    }

    private static String describe(StackTraceElement[] stack) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(stack.length, STACK_DEPTH); i++) b.append("\n        at ").append(stack[i]);
        return b.toString();
    }

    private static void top(StringBuilder out, String name, Map<String, Integer> stacks, int samples) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(stacks.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        for (int i = 0; i < Math.min(3, list.size()); i++) {
            out.append("\n    ").append(name).append(", ").append(list.get(i).getValue()).append(" of ").append(samples).append(" samples:")
                    .append(list.get(i).getKey());
        }
    }
}

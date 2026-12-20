package dev.modding.legacyconnector.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes the game quit when it is closed. 1.7.10 and 1.12.2 ended the process with FML's {@code System.exit}, so a mod's shutdown hook or
 * stuck thread never mattered. The modern client also calls {@code System.exit(0)} once the world is saved, but the JVM then waits for every
 * shutdown hook; one that never returns (a legacy mod's hook waiting on a thread that is gone, a network retry) leaves a process without a
 * window.
 * <ul>
 *   <li>When the game is asked to quit, a daemon thread waits {@value #STOP_DUMP_SECONDS} s; a game still stopping then (world save, server
 *       stop) gets its threads written to {@code logs/legacyconnector-exit-threads.txt}. Nothing is stopped there: a save in progress is
 *       never cut short.</li>
 *   <li>When {@code System.exit} runs, a shutdown hook starts a daemon thread; if the process is still alive after the grace time (default
 *       60 s, {@code -Dlegacyconnector.exitGraceSeconds}, 0 = off) it writes the threads to the same file and halts the JVM. The world is saved
 *       by then (the client exits after the integrated server stopped).</li>
 * </ul>
 */
public final class ExitWatchdog {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Exit");
    private static final long STOP_DUMP_SECONDS = 120;
    private static boolean installed;
    private static volatile boolean stopWatch;

    private ExitWatchdog() {}

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        long grace = dev.modding.legacyconnector.core.flags.Flags.EXIT_GRACE_SECONDS.getInt(60);
        if (grace > 0) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> daemon("LegacyConnector exit watchdog", () -> {
                sleep(grace * 1000L);
                dump("the process was still running " + grace + " s after System.exit; shutdown hooks that did not return: " + stillRunning()
                        + "; halting it");
                Runtime.getRuntime().halt(0);
            }), "LegacyConnector exit watchdog starter"));
        }
        MinecraftForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> {
            if (stopWatch) return;
            stopWatch = true;
            daemon("LegacyConnector stop watchdog", () -> {
                sleep(STOP_DUMP_SECONDS * 1000L);
                dump("the game was still stopping " + STOP_DUMP_SECONDS + " s after it was asked to quit");
            });
        });
    }

    private static void daemon(String name, Runnable body) {
        Thread t = new Thread(body, name);
        t.setDaemon(true);
        t.start();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The threads still alive besides this watchdog, the JVM's own and the thread waiting in {@code System.exit}: during shutdown those are
     * the hook threads that have not returned. Each with its first frame outside the JDK, which names the mod or library code that hangs.
     */
    static String stillRunning() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread t = e.getKey();
            if (t == Thread.currentThread() || !t.isAlive() || t.isDaemon() || "DestroyJavaVM".equals(t.getName())) continue;
            StackTraceElement[] st = e.getValue();
            boolean exiting = false;
            StackTraceElement own = null;
            for (StackTraceElement f : st) {
                if (f.getClassName().equals("java.lang.Shutdown")) exiting = true;
                if (own == null && !f.getClassName().startsWith("java.") && !f.getClassName().startsWith("jdk.") && !f.getClassName().startsWith("sun.")) own = f;
            }
            if (exiting) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append('"').append(t.getName()).append("\" at ").append(own != null ? own : st.length > 0 ? st[0] : "?");
        }
        return sb.length() == 0 ? "none found" : sb.toString();
    }

    private static void dump(String why) {
        StringBuilder sb = new StringBuilder();
        sb.append(LocalDateTime.now()).append(": ").append(why).append("\n\n");
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread t = e.getKey();
            sb.append('"').append(t.getName()).append('"').append(t.isDaemon() ? " daemon" : "").append(' ').append(t.getState()).append('\n');
            for (StackTraceElement f : e.getValue()) sb.append("\tat ").append(f).append('\n');
            sb.append('\n');
        }
        try {
            Path file = FMLPaths.GAMEDIR.get().resolve("logs/legacyconnector-exit-threads.txt");
            Files.createDirectories(file.getParent());
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
            System.err.println("[Legacy Connector] " + why + "; threads written to " + file);
        } catch (IOException | RuntimeException ex) {
            System.err.println("[Legacy Connector] " + why + "; could not write the thread dump: " + ex);
        }
        LOG.error("{}", why);
    }
}

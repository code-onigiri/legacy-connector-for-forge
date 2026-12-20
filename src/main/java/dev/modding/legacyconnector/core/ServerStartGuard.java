package dev.modding.legacyconnector.core;

import java.util.function.IntConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A dedicated server whose start failed ends its process. Vanilla's {@code net.minecraft.server.Main} logs a failed start (data packs that do
 * not load, world data that cannot be read, an exception while the server is created) and returns from {@code main} without calling
 * {@code System.exit}: the JVM then ends only when no non-daemon thread is left, and a mod that made a plain executor while loading (its
 * workers are not daemons) keeps such a process alive at no CPU, forever. The legacy servers ended through FML's {@code System.exit}.
 * <p>Only those logged failures count ({@link #failureLogged}, called from the failure log calls of {@code main}). Every other early return
 * of {@code main} (the EULA not accepted, {@code --initSettings}, {@code --help}, a world that needs another version, a finished
 * {@code --forceUpgrade}) keeps vanilla's behaviour and exit code; so does a {@code main} that returns after the server thread was started.
 * Off with {@code -Dlegacyconnector.exitGraceSeconds=0}, like {@link ExitWatchdog}, which halts the process if a shutdown hook then hangs.
 */
public final class ServerStartGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Exit");
    private static volatile boolean spun;
    private static volatile String failure;
    static IntConsumer exit = System::exit;

    private ServerStartGuard() {}

    /** {@code MinecraftServer.spin}: the server thread is being started. */
    public static void spinning() {
        spun = true;
    }

    /** {@code Main.main} logged that the server cannot start. */
    public static void failureLogged(String what) {
        if (failure == null) failure = what;
    }

    /** {@code Main.main} returned. */
    public static void mainReturned() {
        if (!shouldExit(failure != null, spun, dev.modding.legacyconnector.core.flags.Flags.EXIT_GRACE_SECONDS.getInt(60) > 0)) return;
        LOG.error("Legacy Connector: the dedicated server did not start ({}); ending the process with status 1, which non-daemon threads of a mod would keep alive", failure);
        exit.accept(1);
    }

    /** Whether a return from {@code main} ends the process: only after a logged start failure, before a server thread was started. */
    static boolean shouldExit(boolean failureLogged, boolean serverSpun, boolean enabled) {
        return enabled && failureLogged && !serverSpun;
    }

    static void reset() {
        spun = false;
        failure = null;
    }
}

package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shortens the diagnostic dumps legacy coremods log when one of their patches finds nothing to patch. Their class transformers
 * run against the layer's classes, where many of their targets differ by design; a coremod that prints the whole class it
 * failed on (bytecode listings of hundreds of lines per failure) buried the rest of the log. While a legacy class transformer
 * runs on a thread, a message of more than {@value #MAX_LINES} lines keeps its first {@value #KEPT_LINES} lines in the log; the
 * whole text goes to {@code logs/legacyconnector-coremods.log}. Everything else logs as before.
 */
final class CoremodLogQuiet {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/CoreMods");
    static final int MAX_LINES = 40;
    static final int KEPT_LINES = 8;
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    private static boolean installed;
    private static boolean fileStarted;

    private CoremodLogQuiet() {}

    /** Marks this thread as running a legacy class transformer until {@link #exit()}. */
    static void enter() {
        if (!installed) install();
        DEPTH.get()[0]++;
    }

    static void exit() {
        DEPTH.get()[0]--;
    }

    private static synchronized void install() {
        if (installed) return;
        installed = true;
        try {
            QuietFilter.addToRoot();
        } catch (RuntimeException | LinkageError e) { // without log4j-core: messages stay as they are
            LOG.debug("Coremod log filter not installed", e);
        }
    }

    /** The log4j part, loaded only when installing. */
    private static final class QuietFilter extends AbstractFilter {
        private QuietFilter() {
            super(Filter.Result.NEUTRAL, Filter.Result.NEUTRAL);
        }

        static void addToRoot() {
            if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) return;
            ctx.getConfiguration().getRootLogger().addFilter(new QuietFilter());
            ctx.updateLoggers();
        }

        @Override
        public Filter.Result filter(LogEvent event) {
            int[] depth = DEPTH.get();
            if (depth[0] <= 0 || event.getMessage() == null) return Filter.Result.NEUTRAL;
            String text = event.getMessage().getFormattedMessage();
            if (text == null) return Filter.Result.NEUTRAL;
            int lines = 1, cut = -1;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) != '\n') continue;
                if (++lines == KEPT_LINES + 1) cut = i;
            }
            if (lines <= MAX_LINES) return Filter.Result.NEUTRAL;
            depth[0]--; // the shortened line below logs normally
            try {
                boolean saved = save(event.getLoggerName(), text);
                LOG.info("{}: {}\n  ... {} more line(s) of this message left out{}", shortName(event.getLoggerName()), text.substring(0, cut),
                        lines - KEPT_LINES, saved ? " (whole text in logs/legacyconnector-coremods.log)" : "");
            } finally {
                depth[0]++;
            }
            return Filter.Result.DENY;
        }
    }

    private static String shortName(String logger) {
        if (logger == null || logger.isEmpty()) return "coremod";
        int dot = logger.lastIndexOf('.');
        return dot < 0 ? logger : logger.substring(dot + 1);
    }

    private static synchronized boolean save(String logger, String text) {
        try {
            Path file = Path.of("logs", "legacyconnector-coremods.log");
            Files.createDirectories(file.getParent());
            String entry = "[" + logger + "]\n" + text + "\n\n";
            if (!fileStarted) {
                fileStarted = true;
                Files.writeString(file, entry, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE);
            } else {
                Files.writeString(file, entry, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}

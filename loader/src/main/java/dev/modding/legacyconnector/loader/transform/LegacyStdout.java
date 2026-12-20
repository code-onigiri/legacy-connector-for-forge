package dev.modding.legacyconnector.loader.transform;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * {@code System.out} and {@code System.err} as log lines while legacy coremods run. FML 1.7.10/1.12.2 did the same from launch
 * (TracingPrintStream), so legacy coremods print freely: ASM handlers list what they patched, dependency loaders and agents report
 * progress. Here they run in the loader phase, before Minecraft's bootstrap wraps the streams, and their raw text landed between the
 * structured log events a launcher reads from the console (Prism's log view stopped showing the game log). Each complete line becomes
 * an event of the {@code STDOUT} / {@code STDERR} logger instead. Minecraft's bootstrap replaces both streams later as usual.
 *
 * <p>A log4j appender always writes to the original stream. One configured before this holds that stream already. One configured
 * after it (log4j's configuration started again, or a second logger context, picks up {@code System.out} as it is then: this
 * wrapper) is recognised by its caller and passed straight through. Logging its output again would send every event back into the
 * same appender, which log4j drops as a recursive call: from then on the console, and a launcher's log view, showed only the
 * STDOUT and STDERR lines. Lines this wrapper logs itself pass through by the re-entrancy guard.
 */
final class LegacyStdout {
    private static boolean installed;

    private LegacyStdout() {}

    static synchronized void install() {
        if (installed) return;
        installed = true;
        try {
            Logger out = LogManager.getLogger("STDOUT");
            Logger err = LogManager.getLogger("STDERR");
            System.setOut(wrap(System.out, out, false));
            System.setErr(wrap(System.err, err, true));
        } catch (RuntimeException | LinkageError e) {
            // no log4j: the streams stay as they are
        }
    }

    /** A stream that logs each complete line to {@code logger} and writes appender output straight to {@code original}. */
    static PrintStream wrap(PrintStream original, Logger logger, boolean error) {
        return new PrintStream(new LineLogger(original, logger, error), true, StandardCharsets.UTF_8);
    }

    /** Collects bytes into lines and logs each complete line; passes everything through while a log call of this thread is under way. */
    private static final class LineLogger extends OutputStream {
        private static final ThreadLocal<boolean[]> LOGGING = ThreadLocal.withInitial(() -> new boolean[1]);
        private static final StackWalker WALKER = StackWalker.getInstance();
        /** Every appender call (console, terminal, file; also on an async appender's thread) goes through this class. */
        private static final String APPENDER_CALL = "org.apache.logging.log4j.core.config.AppenderControl";
        private final PrintStream original;
        private final Logger logger;
        private final boolean error;
        private final ThreadLocal<ByteArrayOutputStream> line = ThreadLocal.withInitial(ByteArrayOutputStream::new);

        LineLogger(PrintStream original, Logger logger, boolean error) {
            this.original = original;
            this.logger = logger;
            this.error = error;
        }

        @Override
        public void write(int b) {
            if (LOGGING.get()[0] || (line.get().size() == 0 && fromAppender())) {
                original.write(b);
                return;
            }
            if (b == '\n') {
                flushLine();
                return;
            }
            line.get().write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) {
            if (LOGGING.get()[0] || fromAppender()) {
                original.write(b, off, len);
                return;
            }
            for (int i = off; i < off + len; i++) write(b[i]);
        }

        /** Whether a log4j appender is writing (one that took this wrapper for the console). */
        private static boolean fromAppender() {
            return WALKER.walk(frames -> frames.limit(48).anyMatch(f -> f.getClassName().equals(APPENDER_CALL)));
        }

        private void flushLine() {
            ByteArrayOutputStream buffer = line.get();
            String text = buffer.toString(StandardCharsets.UTF_8);
            buffer.reset();
            if (text.endsWith("\r")) text = text.substring(0, text.length() - 1);
            boolean[] busy = LOGGING.get();
            busy[0] = true;
            try {
                if (error) logger.error(text);
                else logger.info(text);
            } catch (RuntimeException | LinkageError e) {
                original.println(text);
            } finally {
                busy[0] = false;
            }
        }

        @Override
        public void flush() {
            original.flush();
        }
    }
}

package legacyconnector.v1_7_10.cpw.mods.fml.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Questions FML asked the player while a world loaded (a mod's data conversion, missing blocks). The modern game has no such dialog:
 * questions are logged and answered yes, notices logged; {@link #abort} stops loading the world.
 */
public class StartupQuery {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/StartupQuery");

    private final String text;
    private Boolean result;

    private StartupQuery(String text, Boolean result) {
        this.text = text;
        this.result = result;
    }

    public static boolean confirm(String text) {
        LOG.warn("A mod asked to confirm (answered yes): {}", text);
        return true;
    }

    public static void notify(String text) {
        LOG.warn("A mod's startup notice: {}", text);
    }

    public static void abort() {
        throw new AbortedException();
    }

    public static void reset() {
    }

    public static boolean check() {
        return true;
    }

    /** The answer to a question, null for a notice. */
    public Boolean getResult() {
        return result;
    }

    public void setResult(boolean result) {
        this.result = result;
    }

    public String getText() {
        return text;
    }

    public boolean isSynchronous() {
        return false;
    }

    public void finish() {
    }

    public static class AbortedException extends RuntimeException {
        private static final long serialVersionUID = -5933665223696833921L;

        private AbortedException() {
            super("A mod aborted loading the world");
        }
    }
}

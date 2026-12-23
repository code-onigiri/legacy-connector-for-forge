package legacyconnector.v1_12_2.mezz.jei.util;

/** JEI 4 (Minecraft 1.12.2) internals some plugins reach into; here a small working copy. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public final class Log {
    private static final org.apache.logging.log4j.Logger LOGGER = org.apache.logging.log4j.LogManager.getLogger("jei");

    private Log() {}

    public static org.apache.logging.log4j.Logger get() {
        return LOGGER;
    }

    // JEI 2 and 3 (Minecraft 1.8.9 to 1.10.2)
    public static void trace(String message, Object... args) {
        LOGGER.trace(message, args);
    }

    public static void debug(String message, Object... args) {
        LOGGER.debug(message, args);
    }

    public static void info(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void warning(String message, Object... args) {
        LOGGER.warn(message, args);
    }

    public static void error(String message, Object... args) {
        LOGGER.error(message, args);
    }
}

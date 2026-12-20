package legacyconnector.v1_12_2.mcp.mobius.waila.config;

/**
 * Waila 1.12's tooltip format strings (the defaults of its formatting config). Add-ons pass them to {@code String.format} to build the
 * lines they add to the Jade tooltip, so they must never be null.
 */
public class FormattingConfig {
    public static String modNameFormat = "\u00a79\u00a7o%s";
    public static String blockFormat = "\u00a7f%s";
    public static String fluidFormat = "\u00a7f%s";
    public static String entityFormat = "\u00a7f%s";
    public static String metaFormat = "\u00a77[%s@%d]";
}

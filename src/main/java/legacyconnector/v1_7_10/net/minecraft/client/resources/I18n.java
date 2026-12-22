package legacyconnector.v1_7_10.net.minecraft.client.resources;

import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;

/** 1.7.10's client-side translation entry point; the same table as {@link StatCollector}. */
public class I18n {
    /** IC2 reflects the legacy Locale instance from this class during its client reload hook. */
    public static final Locale i18nLocale = LanguageManager.currentLocale;

    public static String format(String key, Object... args) {
        if (args == null || args.length == 0) return StatCollector.translateToLocal(key).replace("%%", "%");
        return StatCollector.translateToLocalFormatted(key, args);
    }
}

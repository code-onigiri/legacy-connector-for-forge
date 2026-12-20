package dev.modding.legacyconnector.api;

import dev.modding.legacyconnector.core.pack.GeneratedTranslations;

/**
 * The translations the layer serves for legacy mods (API 0.5): those registered from code ({@code LanguageRegistry.addName} and friends) and
 * the lang files bundled in legacy jars. Language codes are lower case ({@code en_us}).
 */
public final class LegacyTranslations {
    private LegacyTranslations() {}

    /** The text of {@code key}, or {@code null}: registered from code first, then the legacy jars' bundled lang files. */
    public static String get(String lang, String key) {
        return lang == null || key == null ? null : GeneratedTranslations.get(lang, key);
    }

    /**
     * Adds a translation, served with the layer's generated lang files (as a legacy mod's {@code LanguageRegistry.addName} would). Call it
     * before resources load (by {@code LegacyPhase.LOAD_COMPLETE}); a later call shows after the next resource reload.
     */
    public static void put(String lang, String key, String value) {
        if (lang != null && key != null && value != null) GeneratedTranslations.put(lang, key, value);
    }
}

package dev.modding.legacyconnector.compat.kubejs;

import java.util.Map;

/**
 * Client-side language helper for KubeJS integration (no-op on Forge 1.20.1 where
 * {@code GeneratedTranslations} supplies runtime translations).
 */
final class ZenLangClient {
    private ZenLangClient() {}

    static void add(Object event, Map<String, Map<String, String>> entries) {
        if (entries == null || entries.isEmpty()) return;
        for (var lang : entries.entrySet()) {
            for (var entry : lang.getValue().entrySet()) {
                dev.modding.legacyconnector.core.pack.GeneratedTranslations.put(lang.getKey(), entry.getKey(), entry.getValue());
            }
        }
    }
}

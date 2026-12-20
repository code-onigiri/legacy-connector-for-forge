package dev.modding.legacyconnector.mixinplugin;

import org.spongepowered.asm.mixin.MixinEnvironment;

/** Maps runtime registration calls from LaunchWrapper plugins to the config NeoForge registered at startup. */
public final class LegacyMixinRegistration {
    private static final String PREFIX = "legacyconnector.legacy.";

    private LegacyMixinRegistration() {}

    @SuppressWarnings("deprecation")
    private static boolean alreadyRegistered(String original) {
        // getConfigs() contains only pending configs. The environment also retains those already applied.
        return containsOriginal(MixinEnvironment.getDefaultEnvironment().getMixinConfigs(), original);
    }

    static boolean containsOriginal(Iterable<String> registered, String original) {
        for (String config : registered) {
            if (!config.startsWith(PREFIX)) continue;
            int separator = config.indexOf('.', PREFIX.length());
            if (separator >= 0 && config.substring(separator + 1).equals(original)) return true;
        }
        return false;
    }

    /** {@code MixinBootstrap.init()} of a LaunchWrapper plugin: Mixin is already running under NeoForge, so there is nothing to start. */
    public static void init() {
    }

    /**
     * The translator rewrote every config of a legacy jar it could apply and registered it under {@link #PREFIX}. A config a legacy plugin
     * names that is not among those is the untranslated original (its mixins aim at vanilla classes, its refmap at 1.12 names): registered,
     * one failing injection is a fatal apply error, so it is left out.
     */
    public static void addConfiguration(String config) {
        if (!alreadyRegistered(config)) skipped(config);
    }

    public static void addConfiguration(String config, Object source) {
        if (!alreadyRegistered(config)) skipped(config);
    }

    private static void skipped(String config) {
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Mixin").info("Legacy mixin config {} was not translated (none of its mixins apply here); not registered", config);
    }

    public static void addConfigurations(String... configs) {
        for (String config : configs) addConfiguration(config);
    }

    public static void addConfigurations(String[] configs, Object source) {
        for (String config : configs) addConfiguration(config, source);
    }
}

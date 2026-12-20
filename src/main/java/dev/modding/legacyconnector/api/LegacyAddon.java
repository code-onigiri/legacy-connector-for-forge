package dev.modding.legacyconnector.api;

import java.util.List;

/**
 * Entry point of an addon for legacy mods. Implement it in a class with a public no-argument constructor and declare it in the
 * addon's {@code META-INF/neoforge.mods.toml}:
 *
 * <pre>
 * [modproperties.my_addon_modid]
 * legacyconnector-addon = "com.example.MyAddon"        # or a list: ["com.example.A", "com.example.B"]
 * </pre>
 *
 * (A {@code META-INF/services/dev.modding.legacyconnector.api.LegacyAddon} file works as well.) The addon is a normal NeoForge mod;
 * Legacy Connector instantiates this class once and calls it from the phases below, always on the main thread. An exception in a
 * callback is logged and does not stop the game or the other addons.
 *
 * <p>All callbacks have empty defaults. See {@link LegacyPhase} for what each phase means.
 */
public interface LegacyAddon {
    /** Lower values run first; ties are broken by class name. */
    default int priority() {
        return 0;
    }

    /**
     * Legacy mod ids (see {@link LegacyMod#id()}) that must be present and not failed for this addon to be active. While one is
     * missing the addon gets no callback at all (and its capability adapters are not registered).
     */
    default List<String> requiredLegacyMods() {
        return List.of();
    }

    /** Phase {@link LegacyPhase#DISCOVERED}. */
    default void onLegacyModsDiscovered() {}

    /**
     * Phase {@link LegacyPhase#INTER_MOD} (added in API 0.4): the legacy mods ran init and their own inter-mod messages are queued, but
     * none is delivered yet. Send messages to legacy mods with {@code imc}, as {@code FMLInterModComms.sendMessage} would; the target
     * mod receives them in its IMC event like any other message. {@code imc} is only valid during this call (and the {@code runWhen}
     * actions of the phase).
     */
    default void onLegacyInterMod(LegacyImc imc) {}

    /** Phase {@link LegacyPhase#REGISTERED}. */
    default void onLegacyRegistered() {}

    /** Phase {@link LegacyPhase#LOAD_COMPLETE}. */
    default void onLegacyLoadComplete() {}

    /**
     * A legacy mod failed in a lifecycle phase and was disabled (added in API 0.3). Called right after the failure, between the other
     * phase callbacks, for every failure (also of mods this addon does not use: check {@code mod.id()}). {@code phase} is
     * {@code construction}, {@code preInit}, {@code init}, {@code imc}, {@code postInit} or {@code loadComplete}.
     */
    default void onLegacyModFailed(LegacyMod mod, String phase) {}

    /**
     * Called while NeoForge's {@code RegisterCapabilitiesEvent} is fired: declare which legacy tile entities provide which
     * NeoForge capabilities. Legacy mods are fully loaded then.
     */
    default void registerCapabilities(LegacyCapabilities capabilities) {}
}

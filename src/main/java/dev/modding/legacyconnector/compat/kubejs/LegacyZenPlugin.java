package dev.modding.legacyconnector.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.util.ClassFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * KubeJS 6 (Forge 1.20.1) plugin entry point for Legacy Connector For Forge.
 * Exposes {@code dev.modding.legacyconnector.compat.kubejs} to KubeJS scripts while letting
 * Legacy Connector's built-in {@code core/scripts/LegacyScripts} data-pack pipeline run
 * legacy 1.7.10 / 1.12.2 ZenScript recipes cleanly on Forge 1.20.1.
 */
public final class LegacyZenPlugin extends KubeJSPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ZenScript");

    @Override
    public void registerClasses(dev.latvian.mods.kubejs.script.ScriptType type, ClassFilter filter) {
        filter.allow("dev.modding.legacyconnector.compat.kubejs");
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        // Legacy ZenScript execution on Forge 1.20.1 is handled by core/scripts/LegacyScripts.
        LOG.debug("LegacyZenPlugin registered for KubeJS 6 ({})", event.getType());
    }
}

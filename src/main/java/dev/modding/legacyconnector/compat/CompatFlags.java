package dev.modding.legacyconnector.compat;

import dev.modding.legacyconnector.core.flags.Switch;

/**
 * Switches that name a specific mod. They live here, in a {@code compat} package, so the core registry
 * ({@link dev.modding.legacyconnector.core.flags.Flags}) stays free of mod names; the documentation page lists them with the others.
 */
public enum CompatFlags implements Switch {
    /** Logs why the Palladium flight key handling does or does not act. */
    PALLADIUM_FLIGHT_DEBUG("legacyconnector.debug.palladiumFlight", Type.FLAG, "false", Category.DEBUG,
            "1.20.1 Palladium compat: logs the flight key handling."),
    /** Logs the renderer registrations the Palladium compat sees. */
    PALLADIUM_RENDERER_REGISTRY_DEBUG("legacyconnector.debug.palladiumRendererRegistry", Type.FLAG, "false", Category.DEBUG,
            "1.20.1 Palladium compat: logs the renderer registry calls."),
    // the dev machine audit (compat/nei/MachineAudit): places, feeds and runs every legacy machine a recipe viewer category shows
    MACHINE_AUDIT_TICKS("legacyconnector.machineAuditTicks", Type.INT, "240", Category.TOOL,
            "Machine audit: client ticks each batch of machines runs for."),
    MACHINE_AUDIT_TICK_RATE("legacyconnector.machineAuditTickRate", Type.INT, "200", Category.TOOL,
            "Machine audit: server tick rate (/tick rate) while machines run."),
    MACHINE_AUDIT_SPRINT("legacyconnector.machineAuditSprint", Type.INT, "1000", Category.TOOL,
            "Machine audit: server ticks sprinted after each run round, so slow processes finish."),
    MACHINE_AUDIT_BATCH("legacyconnector.machineAuditBatch", Type.INT, "16", Category.TOOL,
            "Machine audit: machines placed, fed and run side by side at once."),
    MACHINE_AUDIT_MODS("legacyconnector.machineAuditMods", Type.STRING, "unset", Category.TOOL,
            "Machine audit: comma list of mod ids to audit (environment MACHINE_AUDIT_MODS); unset audits every mod."),
    MACHINE_AUDIT_ONLY("legacyconnector.machineAuditOnly", Type.STRING, "unset", Category.TOOL,
            "Machine audit: comma list of machine item ids to rerun (environment MACHINE_AUDIT_ONLY); unset runs every machine."),
    DESERIALIZATION_FILTER("legacyconnector.deserializationFilter", Type.STRING, "unset", Category.COMPAT,
            "Java deserialization filter for hosted legacy mods: enforce, log (allow, but report what enforce would refuse) or off; unset reads legacy.deserializationFilter from legacyconnector.properties (default enforce).");

    private final String property;
    private final Type type;
    private final String defaultText;
    private final Category category;
    private final String description;

    CompatFlags(String property, Type type, String defaultText, Category category, String description) {
        this.property = property;
        this.type = type;
        this.defaultText = defaultText;
        this.category = category;
        this.description = description;
    }

    @Override public String property() { return property; }
    @Override public Type type() { return type; }
    @Override public String defaultText() { return defaultText; }
    @Override public Category category() { return category; }
    @Override public String description() { return description; }
}

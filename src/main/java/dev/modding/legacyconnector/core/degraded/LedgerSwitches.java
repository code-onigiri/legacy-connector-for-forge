package dev.modding.legacyconnector.core.degraded;

/** Whether each diagnostics ledger is on ({@code diag.<name>} in legacyconnector.properties; default on). Read once, then a volatile field read. */
final class LedgerSwitches {
    private static final Boolean[] CACHE = new Boolean[Degraded.Ledger.values().length];

    private LedgerSwitches() {}

    static boolean enabled(Degraded.Ledger ledger) {
        Boolean b = CACHE[ledger.ordinal()];
        if (b == null) {
            boolean on;
            try {
                on = dev.modding.legacyconnector.core.LegacyConfig.diagLedger(ledger.configName);
            } catch (Throwable t) {
                on = true; // no game environment (unit tests) or unreadable config: default on
            }
            CACHE[ledger.ordinal()] = b = on;
        }
        return b;
    }

    /** Forces a ledger on or off (tests); null re-reads the configuration. */
    static void override(Degraded.Ledger ledger, Boolean on) {
        CACHE[ledger.ordinal()] = on;
    }
}

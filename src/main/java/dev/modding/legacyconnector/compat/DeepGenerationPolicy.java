package dev.modding.legacyconnector.compat;

/** Compatibility policies for callbacks whose effects cannot be replayed as deep ores. */
public final class DeepGenerationPolicy {
    private DeepGenerationPolicy() {}

    public static boolean permitsShiftedPass(Object generator) {
        return dev.modding.legacyconnector.compat.mods.thaumcraft.DeepAuraFinalizer.permitsShiftedPass(generator)
                && dev.modding.legacyconnector.compat.mods.dimdoors.DeepGatewayGeneration.permitsShiftedPass(generator)
                && dev.modding.legacyconnector.compat.mods.reccomplex.DeepPopulationSanity.permitsShiftedPass(generator);
    }
}

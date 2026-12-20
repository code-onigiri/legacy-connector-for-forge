package dev.modding.legacyconnector.compat.mods;

/** Installs the per-mod compat that listens to game events itself, so the core names no mod. */
public final class ModHooks {
    private ModHooks() {}

    public static void install() {
        dev.modding.legacyconnector.compat.mods.chromaticraft.RenderTileReset.install();
        dev.modding.legacyconnector.compat.mods.betterstrongholds.StrongholdLocating.install();
    }
}

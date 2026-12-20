package dev.modding.legacyconnector.compat;

import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Wiring of optional library bridges that live under {@code compat/}.
 * On Forge 1.20.1 all external mod integrations are optional and self-guarded.
 */
public final class LibraryCompat {
    private LibraryCompat() {}

    public static void init(IEventBus modBus) {
        // Optional Forge 1.20.1 integrations (JEI, EMI, Curios, Jade, Patchouli, CraftTweaker, KubeJS, TerraBlender)
        // register via their own plugin entrypoints or compat hooks when installed.
    }
}

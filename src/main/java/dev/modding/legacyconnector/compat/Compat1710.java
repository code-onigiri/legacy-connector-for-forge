package dev.modding.legacyconnector.compat;

import dev.modding.legacyconnector.compat.tinkers.FoundryTinkers1710;

/** Registration points for the narrowly scoped 1.7.10 native-mod adapters (each one labelled and keyed by mod id in its own class). */
public final class Compat1710 {
    private Compat1710() {}

    /** Run before the ore dictionary tags and recipes are generated. */
    public static void beforeRecipes() {
        dev.modding.legacyconnector.compat.mods.redpower.RedPowerOreNames.register();
        dev.modding.legacyconnector.compat.mods.redpower.RedPowerCopper.register();
    }

    /** Before the 1.7.10 mods' preInit (the native registries are complete). */
    public static void beforePreInit() {
        dev.modding.legacyconnector.compat.tinkers.TinkersStatics1710.fill();
    }

    public static void register() {
        FoundryTinkers1710.register();
        dev.modding.legacyconnector.compat.invtweaks.InvTweaksContainers.register(); // members its coremod adds to vanilla containers
        dev.modding.legacyconnector.compat.betterquesting.QuestBookBridge.register();
        dev.modding.legacyconnector.compat.hqm.HqmBridge.register();
        dev.modding.legacyconnector.compat.rple.LightColors.register(); // RPLE block light colors for Colorful Lighting
    }
}

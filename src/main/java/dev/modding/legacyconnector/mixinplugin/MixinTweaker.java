package dev.modding.legacyconnector.mixinplugin;

/**
 * Stands in for LaunchWrapper-era Mixin's {@code org.spongepowered.asm.launch.MixinTweaker}, which modern Mixin no longer has. Legacy
 * coremod plugins look the class up to learn whether Mixin is installed (Aqua Acrobatics refuses to load otherwise); Mixin runs under
 * NeoForge, so the answer is yes. Nothing is left for it to do.
 */
public final class MixinTweaker {
    public MixinTweaker() {
    }
}

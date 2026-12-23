package dev.modding.legacyconnector.mixinplugin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A mixin that applies only when one of these mods is installed: hosted (the loader's list of legacy mods, any version) or native. A value
 * {@code <family>:<id>} names one legacy family and no native mod; ids are compared without case. {@link LegacyMixinPlugin#shouldApplyMixin} reads
 * it from the mixin's class file, before the class is loaded.
 * <p>Every compat mixin whose target is a Minecraft or NeoForge class carries it ({@code CompatMixinGateTest}): such a mixin applies to every game,
 * so without the gate a mod's compat code changes the game for everyone (#701: Astral Sorcery's collision mixin on {@code Entity}, beside Lithium,
 * left a method that failed to verify at bootstrap). A compat mixin on the other mod's own class ({@code @Pseudo}, {@code targets = "..."}) needs no
 * gate: Mixin skips it when the class is absent.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface OnlyWithMod {
    String[] value();
}

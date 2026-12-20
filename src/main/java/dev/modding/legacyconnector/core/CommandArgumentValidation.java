package dev.modding.legacyconnector.core;

/**
 * NeoForge's dedicated server runs {@code Commands.validate()} in {@code Main}, before {@code ServerModLoader.load()} has constructed any mod and fired the
 * registry events, so an argument type that a mod registers through a {@code DeferredRegister<ArgumentTypeInfo>} (Forge 1.20.1's way) is unknown at that
 * point. Commands that a mod adds to {@code Commands} directly (a mixin on its constructor, which Forge 1.20.1 let run after mod loading) then fail the whole
 * server start with "Unregistered argument types". During that one check, argument types of classes of translated Forge 1.20.1 mods count as registered;
 * every later use goes through the normal registry, so a type that is really never registered still fails when its command is used.
 */
public final class CommandArgumentValidation {
    private CommandArgumentValidation() {}

    /** Set only while {@code Commands.validate()} runs (single-threaded bootstrap). */
    public static volatile boolean inValidate;

    private static volatile java.util.Set<String> translatedMods;

    /**
     * True for an argument class that belongs to a translated Forge 1.20.1 mod: its module is named after the mod id, which the loader has put in the
     * {@code legacyconnector.forge1201.mods} flag before {@code Main} runs. Classes of Minecraft, NeoForge and native mods stay native (false).
     */
    public static boolean deferredToModLoading(Class<?> argumentClass) {
        return deferredToModLoading(argumentClass.getModule().isNamed() ? argumentClass.getModule().getName() : null, translatedMods());
    }

    /** The decision itself: the class's module name against the translated mods' ids. */
    public static boolean deferredToModLoading(String moduleName, java.util.Set<String> translated) {
        return moduleName != null && translated.contains(moduleName);
    }

    private static java.util.Set<String> translatedMods() {
        java.util.Set<String> s = translatedMods;
        if (s == null) {
            s = new java.util.HashSet<>(java.util.Arrays.asList(dev.modding.legacyconnector.core.flags.Flags.FORGE1201_MODS.get("").split(",")));
            s.remove("");
            translatedMods = s;
        }
        return s;
    }
}

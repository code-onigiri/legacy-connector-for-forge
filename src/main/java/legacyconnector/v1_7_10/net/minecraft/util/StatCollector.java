package legacyconnector.v1_7_10.net.minecraft.util;

import net.minecraft.locale.Language;

public class StatCollector {
    /** Mods reach the live translation table through these (reflection on localizedName.languageList). */
    private static StringTranslate localizedName = StringTranslate.getInstance();
    private static StringTranslate fallbackTranslator = StringTranslate.getInstance();

    public static String translateToLocal(String key) {
        Language lang = Language.getInstance();
        if (key == null || lang.has(key)) return lang.getOrDefault(key);
        // Code-registered translations (LanguageRegistry, StringTranslate) and the jars' own en_US lang files, which FML loaded
        // before constructing the mods: on a server, and on a client before its languages load, no resource pack serves them.
        String registered = dev.modding.legacyconnector.core.pack.GeneratedTranslations.get("en_US", key);
        if (registered != null) return registered;
        String generic = dev.modding.legacyconnector.v1_7_10.bridge.VanillaNames.genericName(key);
        if (generic != null) return generic;
        String modern = mcc$modernKey(key);
        if (modern != null && lang.has(modern)) return lang.getOrDefault(modern);
        String old = dev.modding.legacyconnector.core.VanillaLangKeys.text(lang, key);
        return old != null ? old : lang.getOrDefault(key);
    }

    /** Legacy vanilla keys whose 1.21 counterparts were renamed (vanilla entity names, the spawn egg prefix). */
    private static final java.util.Map<String, String> MCC$ENTITY_RENAMES = java.util.Map.ofEntries(
            java.util.Map.entry("PigZombie", "zombified_piglin"), java.util.Map.entry("LavaSlime", "magma_cube"),
            java.util.Map.entry("Ozelot", "ocelot"), java.util.Map.entry("VillagerGolem", "iron_golem"),
            java.util.Map.entry("SnowMan", "snow_golem"), java.util.Map.entry("MushroomCow", "mooshroom"),
            java.util.Map.entry("EntityHorse", "horse"), java.util.Map.entry("WitherBoss", "wither"),
            java.util.Map.entry("EnderDragon", "ender_dragon"), java.util.Map.entry("CaveSpider", "cave_spider"),
            java.util.Map.entry("PrimedTnt", "tnt"), java.util.Map.entry("FallingSand", "falling_block"),
            java.util.Map.entry("XPOrb", "experience_orb"), java.util.Map.entry("MinecartRideable", "minecart"));

    /** 1.7.10 vanilla potion names ({@code Potion.getName()}, "potion.resistance") whose modern effect ids differ. */
    private static final java.util.Map<String, String> MCC$POTION_RENAMES = java.util.Map.ofEntries(
            java.util.Map.entry("moveSpeed", "speed"), java.util.Map.entry("moveSlowdown", "slowness"),
            java.util.Map.entry("digSpeed", "haste"), java.util.Map.entry("digSlowDown", "mining_fatigue"),
            java.util.Map.entry("damageBoost", "strength"), java.util.Map.entry("heal", "instant_health"),
            java.util.Map.entry("harm", "instant_damage"), java.util.Map.entry("jump", "jump_boost"),
            java.util.Map.entry("confusion", "nausea"), java.util.Map.entry("regeneration", "regeneration"),
            java.util.Map.entry("resistance", "resistance"), java.util.Map.entry("fireResistance", "fire_resistance"),
            java.util.Map.entry("waterBreathing", "water_breathing"), java.util.Map.entry("invisibility", "invisibility"),
            java.util.Map.entry("blindness", "blindness"), java.util.Map.entry("nightVision", "night_vision"),
            java.util.Map.entry("hunger", "hunger"), java.util.Map.entry("weakness", "weakness"), java.util.Map.entry("poison", "poison"),
            java.util.Map.entry("wither", "wither"), java.util.Map.entry("healthBoost", "health_boost"),
            java.util.Map.entry("absorption", "absorption"), java.util.Map.entry("saturation", "saturation"));

    public static String mcc$modernKey(String key) {
        if (key.equals("item.monsterPlacer.name")) return "legacyconnector.spawn_egg_prefix";
        // vanilla potion effect names ("potion.resistance": ChromatiCraft's crystal shard tooltip), "effect.minecraft.resistance" now
        if (key.startsWith("potion.") && key.indexOf('.', 7) < 0) {
            String effect = MCC$POTION_RENAMES.get(key.substring(7));
            if (effect != null) return "effect.minecraft." + effect;
        }
        // vanilla attribute names were camel case in 1.7.10 ("attribute.name.generic.attackDamage"; Tinkers' Construct tool tooltips
        // showed that key) and are snake case now ("attribute.name.generic.attack_damage")
        if (key.startsWith("attribute.name.")) {
            String modern = key.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT);
            return modern.equals(key) ? null : modern;
        }
        // dye colour names: 1.7.10 "item.fireworksCharge.silver" / ".lightBlue" (ProjectE's alchemical bag "Alchemical Bag (White)"), 1.21 "color.minecraft.light_gray"
        if (key.startsWith("item.fireworksCharge.") && key.indexOf('.', 21) < 0 && key.length() > 21) {
            String colour = key.substring(21);
            if (colour.equals("silver")) colour = "light_gray";
            else colour = colour.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT);
            return "color.minecraft." + colour;
        }
        if (key.startsWith("entity.") && key.endsWith(".name") && key.indexOf('.', 7) == key.length() - 5) {
            String name = key.substring(7, key.length() - 5);
            String id = MCC$ENTITY_RENAMES.getOrDefault(name, name.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT));
            return "entity.minecraft." + id;
        }
        // 1.7.10 vanilla block/item names ("tile.stone.name", "item.ingotIron.name", "tile.cloth.red.name")
        return dev.modding.legacyconnector.v1_7_10.bridge.VanillaNames.modernKey(key);
    }

    public static String translateToLocalFormatted(String key, Object... args) {
        String pattern = translateToLocal(key);
        // a number of the wrong kind for its conversion (%d of a double) printed "Format error" in 1.7.10; it is coerced instead
        try {
            return dev.modding.legacyconnector.core.LegacyPrintf.format(pattern, args);
        } catch (RuntimeException e) {
            return "Format error: " + pattern;
        }
    }

    public static String translateToFallback(String key) {
        return translateToLocal(key);
    }

    public static boolean canTranslate(String key) {
        String modern = key == null ? null : mcc$modernKey(key);
        return Language.getInstance().has(key) || modern != null && Language.getInstance().has(modern) || dev.modding.legacyconnector.core.pack.GeneratedTranslations.get("en_US", key) != null
                || dev.modding.legacyconnector.core.VanillaLangKeys.text(Language.getInstance(), key) != null;
    }

    public static long getLastTranslationUpdateTimeInMilliseconds() {
        return 0L;
    }
}

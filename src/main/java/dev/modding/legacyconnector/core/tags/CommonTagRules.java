package dev.modding.legacyconnector.core.tags;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The mapping from facts legacy objects carry to the NeoForge common ({@code c:}) and vanilla tags. Pure functions: the per-version
 * collectors ask the legacy objects and call these. Tag names checked against NeoForge 21.1.268 ({@code Tags.java} and {@code data/c/tags}) and
 * vanilla 1.21.1 ({@code data/minecraft/tags/entity_type}).
 */
public final class CommonTagRules {
    private CommonTagRules() {}

    /**
     * Entity type tags of a legacy entity.
     *
     * @param boss             the legacy boss marker ({@code IBossDisplayData} on 1.7.10, {@code isNonBoss() == false} on 1.12.2)
     * @param creatureAttribute the name of {@code getCreatureAttribute()} ({@code UNDEAD}, {@code ARTHROPOD}, {@code ILLAGER}) or null
     * @param waterMob          the entity lives in water ({@code EntityWaterMob}): it is aquatic and breathes under water
     * @param breathesUnderwater {@code canBreatheUnderwater()}
     */
    public static Set<String> entityTags(boolean boss, String creatureAttribute, boolean waterMob, boolean breathesUnderwater) {
        Set<String> tags = new LinkedHashSet<>();
        if (boss) {
            tags.add("c:bosses");
            // bosses cannot be captured in a mob catcher or teleported by an ender-pearl style item: the tags NeoForge defines for that
            tags.add("c:capturing_not_supported");
            tags.add("c:teleporting_not_supported");
        }
        if (creatureAttribute != null) {
            switch (creatureAttribute) {
                case "UNDEAD" -> tags.add("minecraft:undead");
                case "ARTHROPOD" -> tags.add("minecraft:arthropod");
                case "ILLAGER" -> tags.add("minecraft:illager");
                default -> {
                }
            }
        }
        if (waterMob) tags.add("minecraft:aquatic");
        if (waterMob || breathesUnderwater) tags.add("minecraft:can_breathe_under_water");
        return tags;
    }

    /**
     * The {@code c:foods/*} tag an ore dictionary name stands for, or null. The conventions of the 1.7.10/1.12.2 food mods:
     * {@code listAllfruit}, {@code listAllveggie}, {@code listAllmeatraw}, {@code listAllporkcooked}, {@code listAllfishraw}, {@code foodBread}.
     */
    public static String foodTagFor(String oreName) {
        String n = oreName;
        if (n.startsWith("listAll")) n = n.substring(7);
        else if (n.startsWith("food") && n.length() > 4 && Character.isUpperCase(n.charAt(4))) n = n.substring(4);
        else return null;
        n = n.toLowerCase(Locale.ROOT);
        switch (n) {
            case "fruit", "fruits" -> {
                return "c:foods/fruit";
            }
            case "veggie", "veggies", "vegetable", "vegetables" -> {
                return "c:foods/vegetable";
            }
            case "berry", "berries" -> {
                return "c:foods/berry";
            }
            case "bread" -> {
                return "c:foods/bread";
            }
            case "cookie", "cookies" -> {
                return "c:foods/cookie";
            }
            case "dough" -> {
                return "c:foods/dough";
            }
            case "soup", "soups" -> {
                return "c:foods/soup";
            }
            case "candy", "sweets" -> {
                return "c:foods/candy";
            }
            case "pie", "pies" -> {
                return "c:foods/pie";
            }
            default -> {
            }
        }
        boolean raw = n.endsWith("raw");
        boolean cooked = n.endsWith("cooked");
        if (!raw && !cooked) return null;
        String what = n.substring(0, n.length() - (raw ? 3 : 6));
        String kind = switch (what) {
            case "meat", "beef", "pork", "chicken", "mutton", "rabbit", "venison", "turkey", "duck", "poultry" -> "meat";
            case "fish", "seafood" -> "fish";
            default -> null;
        };
        if (kind == null) return null;
        return "c:foods/" + (raw ? "raw_" : "cooked_") + kind;
    }

    /**
     * The common fluid tags of a legacy fluid: {@code c:gaseous} from the fluid's own flag, and the conventional shared fluid names
     * {@code milk}, {@code honey}, {@code xpjuice}/{@code experience}. Never the vanilla {@code water}/{@code lava} tags (they decide swimming and burning).
     */
    public static Set<String> fluidTags(String fluidName, boolean gaseous) {
        Set<String> tags = new LinkedHashSet<>();
        if (gaseous) tags.add("c:gaseous");
        switch (fluidName) {
            case "milk" -> tags.add("c:milk");
            case "honey" -> tags.add("c:honey");
            case "xpjuice", "experience" -> tags.add("c:experience");
            default -> {
            }
        }
        return tags;
    }
}

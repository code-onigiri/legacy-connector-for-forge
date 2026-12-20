package dev.modding.legacyconnector.compat.bettercombat;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import dev.modding.legacyconnector.core.LegacyConfig;

/**
 * Better Combat weapon data for legacy weapons: one {@code data/<namespace>/weapon_attributes/<item>.json} per weapon item naming a
 * bundled preset as its parent ({@code {"parent": "bettercombat:sword"}}), the format and the preset names of Better Combat's 1.21.1 branch
 * (https://github.com/ZsoltMolnarrr/BetterCombat, {@code common/src/main/resources/data/bettercombat/weapon_attributes}, and its README "Weapon Attributes").
 * The files are inert without Better Combat. Reach and the attack list come from the preset. Only classes that were weapons or the tool of a
 * preset: sword, axe and pickaxe have presets, the hoe and the shovel have none (they stay out). The versions' collectors choose the items.
 */
public final class BetterCombatWeapons {
    private BetterCombatWeapons() {}

    public static boolean enabled() {
        return LegacyConfig.compat("betterCombatWeapons", true);
    }

    /** The preset of a legacy weapon class kind ({@code sword}, {@code axe}, {@code pickaxe}), or null. */
    public static String preset(String kind) {
        return switch (kind) {
            case "sword", "axe", "pickaxe" -> "bettercombat:" + kind;
            default -> null;
        };
    }

    /** The data file path of an item id ({@code mod:thing} becomes {@code data/mod/weapon_attributes/thing.json}). */
    public static String path(String itemId) {
        int colon = itemId.indexOf(':');
        return "data/" + itemId.substring(0, colon) + "/weapon_attributes/" + itemId.substring(colon + 1) + ".json";
    }

    public static void add(Map<String, Supplier<byte[]>> out, String itemId, String kind) {
        String preset = preset(kind);
        if (preset == null) return;
        byte[] bytes = ("{\"parent\":\"" + preset + "\"}").getBytes(StandardCharsets.UTF_8);
        out.putIfAbsent(path(itemId), () -> bytes);
    }
}

package dev.modding.legacyconnector.v1_7_10.client;

import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 1.7.10's water textures were blue; the modern ones are grey and tinted by the renderer. Legacy code that draws the water
 * icon itself (Thaumcraft's crucible, mods' tanks) would show grey water, so legacy names of the water icons resolve to
 * copies of the modern textures pre-tinted with the default water colour.
 */
public final class LegacyWater {
    private LegacyWater() {
    }

    /** The sprite a legacy water icon name resolves to, or null when the name is not one of them. */
    public static String sprite(String bareName) {
        return switch (bareName) {
            case "water_still", "water" -> "legacyconnector:block/legacy_water_still";
            case "water_flow", "water_flowing" -> "legacyconnector:block/legacy_water_flow";
            default -> null;
        };
    }

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        for (String name : new String[] {"water_still", "water_flow"}) {
            byte[] tinted = tint(LegacySprites.vanillaTexture("textures/block/" + name + ".png"));
            if (tinted == null) continue;
            out.put("assets/legacyconnector/textures/block/legacy_" + name + ".png", () -> tinted);
            byte[] meta = LegacySprites.vanillaTexture("textures/block/" + name + ".png.mcmeta");
            if (meta != null) out.put("assets/legacyconnector/textures/block/legacy_" + name + ".png.mcmeta", () -> meta);
        }
    }

    private static byte[] tint(byte[] png) {
        if (png == null) return null;
        try {
            return dev.modding.legacyconnector.core.pack.WaterTint.tint(png);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}

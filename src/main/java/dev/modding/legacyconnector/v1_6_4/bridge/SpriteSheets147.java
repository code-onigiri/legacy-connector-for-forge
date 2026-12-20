package dev.modding.legacyconnector.v1_6_4.bridge;

import legacyconnector.v1_7_10.net.minecraft.util.IIcon;

public final class SpriteSheets147 {
    public static final String TERRAIN = "/terrain.png";
    public static final String ITEMS = "/gui/items.png";
    private SpriteSheets147() {}
    public static boolean isCutSheet(String sheet) { return false; }
    public static String normalize(String path) { return path == null ? "" : path; }
    public static String slug(String path) { return path == null ? "" : path.replaceAll("[^a-z0-9_]", "_"); }
    public static IIcon icon(String sheet, int index, boolean terrain) { return null; }
    public static IIcon mcc$icon(Object owner, int index) { return null; }
}

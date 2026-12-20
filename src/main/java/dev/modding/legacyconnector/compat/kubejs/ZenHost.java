package dev.modding.legacyconnector.compat.kubejs;

import java.util.List;

/**
 * What translated ZenScript asks of the game: item and ore lookups, loaded mods, liquids and the log. {@link GameZenHost} answers from the
 * running game; tests pass a fake, so the runtime ({@link LegacyZen}, {@link Z} and the values) runs without Minecraft.
 */
public interface ZenHost {
    /** An item a lookup returned: the script name ({@code mod:name}, a legacy or a modern id) and metadata. */
    record ItemRef(String name, int meta) {}

    /** The modern item id of {@code name}/{@code meta} as a script of {@code version} names it, or null when nothing has that name. */
    String modernItemId(String version, String name, int meta);

    /** The item tag (as {@code namespace:path}) an ore dictionary name stands for. */
    String oreTag(String ore);

    /** The items an ore dictionary name holds now (the legacy ore dictionary, then the bound tag). */
    List<ItemRef> oreItems(String version, String ore);

    /**
     * A property of an item: {@code displayName}, {@code name} (translation key), {@code maxStackSize}, {@code maxDamage},
     * {@code damageable}, {@code ores} (list of ore names). Null when unknown.
     */
    Object itemProperty(String version, String name, int meta, String property);

    /** Items whose registry name matches {@code regex}. */
    List<ItemRef> itemsByRegex(String regex);

    /** True when a mod with this id is loaded (a legacy mod of any version, or a modern mod). */
    boolean modLoaded(String id);

    /** The ids of the loaded mods, legacy and modern. */
    List<String> loadedMods();

    /** True when a liquid of that name exists (legacy fluid name or modern id). */
    boolean liquidExists(String name);

    /** {@code info}, {@code warn} or {@code error}. */
    void log(String level, String message);

    /** What a script item with that legacy data tag becomes (the layer's legacy-NBT conversion), or null when it cannot be worked out. */
    default dev.modding.legacyconnector.core.scripts.ScriptRecipeJson.TagForm tagged(String version, String name, int meta,
                                                                                         java.util.Map<String, Object> tag) {
        return null;
    }

    /** The modern fluid id of a liquid as a script of {@code version} names it, or null. */
    default String fluidId(String version, String liquid) {
        return switch (liquid) {
            case "water", "lava" -> "minecraft:" + liquid;
            default -> null;
        };
    }

    /** Every ore dictionary name of that version ({@code for entry in oreDict}). */
    default List<String> oreNames(String version) {
        return List.of();
    }

    /** The legacy numeric id of an enchantment ({@code minecraft:looting}), or -1. */
    default int enchantmentId(String version, String name) {
        return ZEnchantment.vanillaId(name);
    }

    /** Whether the script item names a block the layer hosts (a legacy mod's block, whose properties a script may still set). */
    default boolean legacyBlock(String version, String name) {
        return false;
    }

    /** Whether the liquid is a fluid the layer hosts (a legacy mod's fluid with the layer's own fluid type). */
    default boolean legacyFluid(String version, String liquid) {
        return false;
    }

    /** The modern entity type id of a legacy entity name ({@code <entity:x>}), or null when there is none. */
    default String entityId(String version, String name) {
        return name.indexOf(':') < 0 ? "minecraft:" + name : name;
    }

    /**
     * The loot table a legacy chest category ({@code dungeonChest}, ...) became and how many items it rolled per chest (its minimum and
     * maximum averaged), or null.
     */
    default ChestTable chestTable(String category) {
        return null;
    }

    /** A legacy chest category's table. */
    record ChestTable(String table, double rolls) {}
}

package dev.modding.legacyconnector.compat.kubejs;

import java.util.List;

/**
 * MineTweaker's {@code vanilla} global: {@code vanilla.seeds} (what tall grass drops) and {@code vanilla.loot} (chest loot). Both become
 * loot changes ({@link ZenChanges#loot}), which the KubeJS plugin writes as {@code legacyconnector:script_loot} global loot modifiers on the
 * grass tables and on the tables the legacy chest categories became.
 */
final class ZVanilla implements ZenObject {
    static final ZVanilla INSTANCE = new ZVanilla();

    /** The modern tables of 1.7.10's tall grass (grass and fern, both heights). */
    static final List<String> GRASS = List.of("minecraft:blocks/short_grass", "minecraft:blocks/tall_grass", "minecraft:blocks/fern",
            "minecraft:blocks/large_fern");
    /** 1.7.10 dropped a seed from 1 in 8 grass blocks, picked by weight among the seeds (wheat seeds: 10). */
    private static final double SEED_CHANCE = 1.0 / 8.0;
    private static final int WHEAT_SEED_WEIGHT = 10;
    /** As the layer's chest bridge assumes for a vanilla chest's total weight. */
    private static final double VANILLA_CHEST_WEIGHT = 100.0;

    @Override
    public String typeName() {
        return "IVanilla";
    }

    @Override
    public Object zget(Z z, String member) {
        return switch (member) {
            case "seeds" -> SEEDS;
            case "loot" -> LOOT;
            default -> Z.NONE;
        };
    }

    /** The modern item id of a script stack, or null with an error line. */
    static String itemId(Z z, Object v, String what) {
        Object o = Z.norm(v);
        if (o instanceof ZItem.Weighted w) o = w.item();
        if (!(o instanceof ZItem i)) {
            z.error(what + ": not an item: " + Z.str(o));
            return null;
        }
        String id = z.host().modernItemId(z.version(), i.name, i.meta);
        if (id == null && !z.ignoreBracketErrors()) z.error(what + ": unknown item <" + i.name + (i.meta > 0 ? ":" + i.meta : "") + ">");
        return id;
    }

    private static final ZenObject SEEDS = new ZenObject() {
        @Override
        public String typeName() {
            return "ISeedRegistry";
        }

        @Override
        public Object zcall(Z z, String member, List<Object> args) {
            if (args.isEmpty()) return Z.NONE;
            switch (member) {
                case "removeSeed" -> {
                    String id = itemId(z, args.get(0), "vanilla.seeds.removeSeed");
                    if (id != null) z.changes().loot.add(new ZenChanges.Loot(GRASS, false, List.of(id), null, 0, 0, 0f));
                }
                case "addSeed" -> {
                    Object v = Z.norm(args.get(0));
                    double weight = v instanceof ZItem.Weighted w ? w.chance() * 100.0 : WHEAT_SEED_WEIGHT;
                    int amount = v instanceof ZItem.Weighted w ? w.item().amount : v instanceof ZItem i ? i.amount : 1;
                    String id = itemId(z, v, "vanilla.seeds.addSeed");
                    float chance = (float) (SEED_CHANCE * weight / (WHEAT_SEED_WEIGHT + weight));
                    if (id != null) z.changes().loot.add(new ZenChanges.Loot(GRASS, false, List.of(), id, Math.max(1, amount), Math.max(1, amount), chance));
                }
                default -> {
                    return Z.NONE;
                }
            }
            return null;
        }
    };

    private static final ZenObject LOOT = new ZenObject() {
        @Override
        public String typeName() {
            return "ILootRegistry";
        }

        @Override
        public Object zcall(Z z, String member, List<Object> args) {
            if (args.size() < 2) return Z.NONE;
            String category = Z.str(args.get(0));
            ZenHost.ChestTable table = z.host().chestTable(category);
            switch (member) {
                case "removeChestLoot" -> {
                    if (table == null) return unknown(z, member, category);
                    String id = itemId(z, args.get(1), "vanilla.loot." + member);
                    if (id != null) z.changes().loot.add(new ZenChanges.Loot(List.of(table.table()), false, List.of(id), null, 0, 0, 0f));
                }
                case "addChestLoot" -> {
                    if (table == null) return unknown(z, member, category);
                    Object v = Z.norm(args.get(1));
                    double weight = v instanceof ZItem.Weighted w ? w.chance() * 100.0 : 1.0;
                    int min = args.size() > 2 ? Z.toInt(args.get(2)) : 1;
                    int max = args.size() > 3 ? Z.toInt(args.get(3)) : min;
                    String id = itemId(z, v, "vanilla.loot." + member);
                    // the chest rolled its weighted list table.rolls() times; this entry's share of an assumed vanilla weight of 100
                    float chance = (float) Math.min(1.0, table.rolls() * weight / (weight + VANILLA_CHEST_WEIGHT));
                    if (id != null) z.changes().loot.add(new ZenChanges.Loot(List.of(table.table()), false, List.of(), id, Math.max(1, min),
                            Math.max(Math.max(1, min), max), chance));
                }
                default -> {
                    return Z.NONE;
                }
            }
            return null;
        }

        private Object unknown(Z z, String member, String category) {
            z.error("vanilla.loot." + member + ": no loot table for the chest category " + category);
            return null;
        }
    };
}

package dev.modding.legacyconnector.compat.kubejs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code <enchantment:minecraft:looting>} ({@code IEnchantmentDefinition}): {@code id} is the legacy numeric id (what the legacy {@code ench}
 * tag holds), {@code makeEnchantment(level)} an {@code IEnchantment} whose {@code makeTag()} is that tag, which a recipe result's
 * {@code withTag} then converts to the modern enchantments (the layer's legacy-NBT conversion).
 */
record ZEnchantment(String name, int id) implements ZenObject {
    static int vanillaId(String name) {
        String n = name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
        if (n.equals("sweeping")) n = "sweeping_edge"; // 1.12's name
        for (var e : dev.modding.legacyconnector.core.scripts.ScriptStacks.VANILLA_ENCHANTMENTS.entrySet()) {
            if (e.getValue().equals(n)) return e.getKey();
        }
        return -1;
    }

    static Object of(Z z, String name) {
        int id = z.host().enchantmentId(z.version(), name);
        if (id < 0 && !z.ignoreBracketErrors()) z.warnOnce("unknown enchantment <enchantment:" + name + ">");
        return new ZEnchantment(name, id);
    }

    @Override
    public String typeName() {
        return "IEnchantmentDefinition";
    }

    @Override
    public Object zget(Z z, String member) {
        return switch (member) {
            case "id" -> id;
            case "name", "registryName" -> name;
            default -> Z.NONE;
        };
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        return switch (member) {
            case "makeEnchantment" -> new Level(this, args.isEmpty() ? 1 : Z.toInt(args.get(0)));
            default -> Z.NONE;
        };
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        Object o = Z.norm(other);
        boolean same = o instanceof ZEnchantment e && (e.name.equalsIgnoreCase(name) || e.id >= 0 && e.id == id)
                || o instanceof Number n && id >= 0 && n.intValue() == id;
        return switch (op) {
            case "==" -> same;
            case "!=" -> !same;
            default -> Z.NONE;
        };
    }

    @Override
    public String toString() {
        return "<enchantment:" + name + ">";
    }

    /** {@code IEnchantment}: a definition at a level. */
    record Level(ZEnchantment definition, int level) implements ZenObject {
        @Override
        public String typeName() {
            return "IEnchantment";
        }

        @Override
        public Object zget(Z z, String member) {
            return switch (member) {
                case "definition" -> definition;
                case "level" -> level;
                default -> Z.NONE;
            };
        }

        @Override
        public Object zcall(Z z, String member, List<Object> args) {
            return switch (member) {
                case "makeTag" -> {
                    // the legacy item tag of this enchantment: {ench: [{id: <short>, lvl: <short>}]}
                    Map<String, Object> e = new LinkedHashMap<>();
                    e.put("id", (short) Math.max(0, definition.id));
                    e.put("lvl", (short) level);
                    List<Object> list = new ArrayList<>(List.of(e));
                    Map<String, Object> tag = new LinkedHashMap<>();
                    tag.put("ench", list);
                    yield ZData.of(tag);
                }
                default -> Z.NONE;
            };
        }
    }
}

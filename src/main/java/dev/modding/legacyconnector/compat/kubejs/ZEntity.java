package dev.modding.legacyconnector.compat.kubejs;

import java.util.List;

/**
 * {@code <entity:mod:name>} ({@code IEntityDefinition}): its drops change through {@code clearDrops}, {@code removeDrop}, {@code addDrop}
 * and {@code addPlayerOnlyDrop}, which CraftTweaker applied in the living-drops event, as {@code core/scripts/ScriptEntityDrops} does.
 * {@code addDropFunction} keeps the script function, which the same event calls per death after the other changes.
 */
record ZEntity(String name) implements ZenObject {
    @Override
    public String typeName() {
        return "IEntityDefinition";
    }

    private String modern(Z z) {
        return z.host().entityId(z.version(), name);
    }

    @Override
    public Object zget(Z z, String member) {
        return switch (member) {
            case "id" -> name;
            case "name" -> name.indexOf(':') < 0 ? name : name.substring(name.indexOf(':') + 1);
            default -> Z.NONE;
        };
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        switch (member) {
            case "clearDrops" -> drop(z, "clear", null, 0, 0, 1f);
            case "removeDrop" -> {
                if (args.isEmpty()) return null;
                String item = ZVanilla.itemId(z, args.get(0), "IEntityDefinition.removeDrop");
                if (item != null) drop(z, "remove", item, 0, 0, 1f);
            }
            case "addDrop", "addPlayerOnlyDrop" -> {
                if (args.isEmpty()) return null;
                Object stack = Z.norm(args.get(0));
                float chance = stack instanceof ZItem.Weighted w ? w.chance() : 1f;
                int amount = stack instanceof ZItem.Weighted w ? w.item().amount : stack instanceof ZItem i ? i.amount : 1;
                int min = args.size() > 1 ? Z.toInt(args.get(1)) : 0;
                int max = args.size() > 2 ? Z.toInt(args.get(2)) : 0;
                if (args.size() > 3) chance = (float) Z.toDouble(args.get(3));
                if (min <= 0 && max <= 0) min = max = Math.max(1, amount); // no range: the stack's own amount
                if (max < min) max = min;
                String item = ZVanilla.itemId(z, stack, "IEntityDefinition." + member);
                if (item != null) drop(z, member.equals("addDrop") ? "add" : "addPlayer", item, min, max, chance);
            }
            case "addDropFunction" -> {
                String key = args.isEmpty() ? null : z.function("drop", args.get(0));
                if (key == null) z.changes().loss("IEntityDefinition.addDropFunction without a script function");
                else drop(z, "function", key, 0, 0, 1f);
            }
            default -> {
                return Z.NONE;
            }
        }
        return null;
    }

    private void drop(Z z, String kind, String item, int min, int max, float chance) {
        String entity = modern(z);
        if (entity == null) {
            if (!z.ignoreBracketErrors()) z.error("unknown entity <entity:" + name + ">");
            return;
        }
        z.changes().drops.add(new ZenChanges.Drop(entity, kind, item, min, max, chance));
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        return switch (op) {
            case "==" -> other instanceof ZEntity e && e.name.equalsIgnoreCase(name);
            case "!=" -> !(other instanceof ZEntity e && e.name.equalsIgnoreCase(name));
            default -> Z.NONE;
        };
    }

    @Override
    public String toString() {
        return "<entity:" + name + ">";
    }
}

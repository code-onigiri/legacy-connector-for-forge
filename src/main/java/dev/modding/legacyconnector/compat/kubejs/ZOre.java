package dev.modding.legacyconnector.compat.kubejs;

import java.util.ArrayList;
import java.util.List;

/**
 * An ore dictionary entry ({@code <ore:name>}, {@code IOreDictEntry}). Its items are the legacy ore dictionary's and the bound tag's;
 * {@code add}/{@code remove} edit the item tag the name stands for, as the data path does.
 */
record ZOre(String name, int amount) implements ZenObject {
    @Override
    public String typeName() {
        return "IOreDictEntry";
    }

    List<Object> items(Z z) {
        List<Object> out = new ArrayList<>();
        for (ZenHost.ItemRef ref : z.host().oreItems(z.version(), name)) out.add(ZItem.of(z.version(), ref.name(), ref.meta()));
        return out;
    }

    boolean contains(Z z, Object other) {
        if (other instanceof ZOre o) return o.name.equals(name);
        if (!(other instanceof ZItem item)) return false;
        String id = item.modernId(z);
        for (Object o : items(z)) {
            ZItem i = (ZItem) o;
            if (i.matches(item) || id != null && id.equals(i.modernId(z))) return true;
        }
        return false;
    }

    @Override
    public Object zget(Z z, String member) {
        switch (member) {
            case "name", "displayName" -> {
                return name;
            }
            case "amount" -> {
                return amount;
            }
            case "items", "itemArray" -> {
                return items(z);
            }
            case "firstItem" -> {
                List<Object> items = items(z);
                return items.isEmpty() ? null : items.get(0);
            }
            case "empty", "isEmpty" -> {
                return items(z).isEmpty();
            }
            case "liquids" -> {
                return new ArrayList<>();
            }
            case "commandString" -> {
                return toString();
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        String tag = z.host().oreTag(name);
        switch (member) {
            case "add", "addItems", "remove", "removeItems" -> {
                boolean add = member.startsWith("add");
                z.changes().count("oreDict." + member);
                for (Object a : args) {
                    for (Object x : Z.flatten(a)) {
                        if (x instanceof ZItem item) {
                            String id = item.modernId(z);
                            if (id == null) {
                                z.warnOnce("unknown item " + item + " in " + this + "." + member);
                                continue;
                            }
                            if (add) z.changes().tagAdd(tag, id);
                            else z.changes().tagRemove(tag, id);
                        } else if (x instanceof ZOre other && add) {
                            z.changes().tagAdd(tag, "#" + z.host().oreTag(other.name()));
                        }
                    }
                }
                return null;
            }
            case "addAll", "mirror" -> {
                z.changes().count("oreDict." + member);
                for (Object a : args) {
                    if (a instanceof ZOre other) {
                        z.changes().tagAdd(tag, "#" + z.host().oreTag(other.name()));
                        if (member.equals("mirror")) z.changes().tagAdd(z.host().oreTag(other.name()), "#" + tag);
                    }
                }
                return null;
            }
            case "contains", "matches", "matchesExact" -> {
                return !args.isEmpty() && contains(z, args.get(0));
            }
            case "amount", "withAmount" -> {
                return new ZOre(name, args.isEmpty() ? 1 : Z.toInt(args.get(0)));
            }
            case "or" -> {
                return ZOr.of(this, args.isEmpty() ? null : args.get(0));
            }
            case "marked", "reuse", "noReturn", "giveBack", "transformDamage", "transformReplace", "anyDamage", "onlyDamaged" -> {
                return this;
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        return switch (op) {
            case "*" -> Z.isNumber(other) ? new ZOre(name, Z.toInt(other)) : Z.NONE;
            case "|" -> ZOr.of(this, other);
            case "in", "has" -> contains(z, other);
            default -> Z.NONE;
        };
    }

    @Override
    public String toString() {
        return "<ore:" + name + ">" + (amount != 1 ? " * " + amount : "");
    }
}

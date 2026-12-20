package dev.modding.legacyconnector.compat.kubejs;

import java.util.ArrayList;
import java.util.List;

/** Ingredient alternatives ({@code a | b}, {@code IIngredient}): a recipe accepts any of them. */
record ZOr(List<Object> options) implements ZenObject {
    static ZOr of(Object a, Object b) {
        List<Object> out = new ArrayList<>();
        add(out, a);
        add(out, b);
        return new ZOr(List.copyOf(out));
    }

    private static void add(List<Object> out, Object v) {
        if (v instanceof ZOr or) out.addAll(or.options);
        else if (v != null) out.add(v);
    }

    @Override
    public String typeName() {
        return "IIngredient";
    }

    @Override
    public Object zget(Z z, String member) {
        switch (member) {
            case "items", "itemArray" -> {
                List<Object> out = new ArrayList<>();
                for (Object o : options) {
                    if (o instanceof ZItem i) out.add(i);
                    else if (o instanceof ZOre ore) out.addAll(ore.items(z));
                }
                return out;
            }
            case "amount" -> {
                return options.isEmpty() ? 1 : z.get(options.get(0), "amount");
            }
            case "commandString" -> {
                return toString();
            }
            case "anyDamage", "noReturn", "reuse", "anyAmount", "transformDamage", "giveBack" -> {
                return zcall(z, member, List.of());
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        switch (member) {
            case "or" -> {
                return of(this, args.isEmpty() ? null : args.get(0));
            }
            case "contains", "matches" -> {
                for (Object o : options) if (Z.truthyStatic(z.op("in", o, args.isEmpty() ? null : args.get(0)))) return true;
                return false;
            }
            default -> {
                // a modifier applies to every alternative
                List<Object> out = new ArrayList<>();
                for (Object o : options) {
                    Object r = o instanceof ZenObject zo ? zo.zcall(z, member, args) : Z.NONE;
                    if (r == Z.NONE) return Z.NONE;
                    out.add(r);
                }
                return new ZOr(List.copyOf(out));
            }
        }
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        switch (op) {
            case "|" -> {
                return of(this, other);
            }
            case "*" -> {
                return zcall(z, "amount", List.of(other));
            }
            case "in", "has" -> {
                return zcall(z, "contains", List.of(other));
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Object o : options) sb.append(sb.isEmpty() ? "" : " | ").append(o);
        return sb.toString();
    }
}

package dev.modding.legacyconnector.compat.kubejs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A ZenScript {@code IData} value: a map, list, string, number or boolean ({@code {display: {Name: "x"}} as IData}, an item's tag).
 * Member reads on a map read its keys; {@code asInt()}, {@code asString()}, {@code memberGet(key)} and friends convert.
 */
final class ZData implements ZenObject {
    final Object value;

    private ZData(Object value) {
        this.value = value;
    }

    static ZData of(Object v) {
        return v instanceof ZData d ? d : new ZData(unwrap(v));
    }

    /** The plain Java value of a data value or a value about to become one (maps and lists copied, nested data unwrapped). */
    static Object unwrap(Object v) {
        if (v instanceof ZData d) return d.value;
        if (v instanceof Map<?, ?> m) {
            Map<Object, Object> out = new LinkedHashMap<>();
            for (var e : m.entrySet()) out.put(Z.key(e.getKey()), unwrap(e.getValue()));
            return out;
        }
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object o : l) out.add(unwrap(o));
            return out;
        }
        return Z.norm(v);
    }

    /** A child value as script code sees it: maps and lists stay data, scalars plain. */
    private static Object child(Object v) {
        return v instanceof Map<?, ?> || v instanceof List<?> ? new ZData(v) : v;
    }

    @Override
    public String typeName() {
        return "IData";
    }

    @Override
    public Object zget(Z z, String member) {
        if (value instanceof Map<?, ?> m) {
            if (m.containsKey(member)) return child(m.get(member));
            return switch (member) {
                case "length", "size" -> m.size();
                case "keySet", "keys" -> new ArrayList<>(m.keySet());
                default -> null; // a missing key reads as null, as in CraftTweaker
            };
        }
        if (value instanceof List<?> l && (member.equals("length") || member.equals("size"))) return l.size();
        if (value instanceof String s && member.equals("length")) return s.length();
        return Z.NONE;
    }

    @Override
    public Object zindex(Z z, Object key) {
        if (value instanceof List<?> l && Z.isNumber(key)) {
            int i = Z.toInt(key);
            return i >= 0 && i < l.size() ? child(l.get(i)) : null;
        }
        if (value instanceof Map<?, ?> m) return child(m.get(Z.key(key)));
        return null;
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        Object a0 = args.isEmpty() ? null : args.get(0);
        switch (member) {
            case "asString" -> {
                return value instanceof String s ? s : Z.str(value);
            }
            case "asInt", "asShort", "asByte" -> {
                return Z.toInt(scalar());
            }
            case "asLong" -> {
                return Z.toLong(scalar());
            }
            case "asFloat", "asDouble" -> {
                return Z.floating(Z.toDouble(scalar()));
            }
            case "asBool" -> {
                Object s = scalar();
                return s instanceof Boolean b ? b : Z.toDouble(s) != 0;
            }
            case "asList" -> {
                List<Object> out = new ArrayList<>();
                if (value instanceof List<?> l) for (Object o : l) out.add(child(o));
                return out;
            }
            case "asMap" -> {
                Map<Object, Object> out = new LinkedHashMap<>();
                if (value instanceof Map<?, ?> m) for (var e : m.entrySet()) out.put(e.getKey(), child(e.getValue()));
                return out;
            }
            case "asIntArray", "asByteArray" -> {
                List<Object> out = new ArrayList<>();
                if (value instanceof List<?> l) for (Object o : l) out.add(Z.toInt(o));
                return out;
            }
            case "memberGet" -> {
                return zindex(z, a0);
            }
            case "memberSet" -> {
                if (value instanceof Map<?, ?> m && args.size() > 1) {
                    @SuppressWarnings("unchecked") Map<Object, Object> mm = (Map<Object, Object>) m;
                    mm.put(Z.key(a0), unwrap(args.get(1)));
                }
                return null;
            }
            case "contains", "has" -> {
                if (value instanceof Map<?, ?> m) return m.containsKey(Z.key(a0));
                if (value instanceof List<?> l) return l.contains(unwrap(a0));
                return false;
            }
            case "length", "size" -> {
                return zget(z, "length");
            }
            case "update", "deepUpdate" -> {
                return zop(z, "+", a0);
            }
            case "toNBTString", "toJson", "toString" -> {
                return String.valueOf(value);
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    private Object scalar() {
        if (value instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return value;
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        Object o = unwrap(other);
        switch (op) {
            case "+" -> {
                if (value instanceof Map<?, ?> m && o instanceof Map<?, ?> add) {
                    Map<Object, Object> out = new LinkedHashMap<>(m);
                    for (var e : add.entrySet()) {
                        Object old = out.get(e.getKey());
                        out.put(e.getKey(), old instanceof Map<?, ?> && e.getValue() instanceof Map<?, ?>
                                ? new ZData(old).zop(z, "+", e.getValue()) instanceof ZData d ? d.value : e.getValue() : e.getValue());
                    }
                    return new ZData(out);
                }
                if (value instanceof List<?> l) {
                    List<Object> out = new ArrayList<>(l);
                    if (o instanceof List<?> add) out.addAll(add);
                    else out.add(o);
                    return new ZData(out);
                }
                if (value instanceof String s) return s + Z.str(o);
                return Z.NONE;
            }
            case "-" -> {
                if (value instanceof Map<?, ?> m) {
                    Map<Object, Object> out = new LinkedHashMap<>(m);
                    if (o instanceof Map<?, ?> rm) rm.keySet().forEach(out::remove);
                    else out.remove(Z.key(o));
                    return new ZData(out);
                }
                return Z.NONE;
            }
            case "in", "has" -> {
                return zcall(z, "contains", java.util.Arrays.asList(o));
            }
            case "==" -> {
                return Objects.equals(value, o);
            }
            case "!=" -> {
                return !Objects.equals(value, o);
            }
            default -> {
                return Z.NONE;
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ZData d && Objects.equals(value, d.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}

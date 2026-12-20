package dev.modding.legacyconnector.compat.kubejs;

import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.Scriptable;
import dev.latvian.mods.rhino.ScriptableObject;
import dev.latvian.mods.rhino.Undefined;
import dev.latvian.mods.rhino.Wrapper;
import dev.latvian.mods.rhino.util.RemapForJS;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import dev.modding.legacyconnector.core.scripts.ScriptParser;

/**
 * The per-file runtime object of a translated ZenScript file: every value operation of the translated code goes through it (see the
 * output contract in {@code zen/ZenTranslator}). One {@code Z} per file and run; it knows the file's version (item names are looked up
 * as that version spells them), path and {@code #ignoreBracketErrors}.
 *
 * <p>Numbers: JavaScript has one number type, ZenScript has int and float. Integral values are {@link Integer}/{@link Long} or a whole
 * {@link Double} from a JavaScript literal; floating values are a {@link Float} (a whole float literal reaches the runtime as
 * {@code Z.float(2.0)}, a {@code Float}) or a fractional {@link Double}. {@code /} of two integral values is integer division, as in
 * ZenScript; results keep the kind ({@link #floating} gives a whole floating result back as a {@code Float}).
 */
public final class Z {
    /** "No such member": returned by {@link ZenObject} lookups, never seen by scripts. */
    static final Object NONE = new Object() {
        @Override
        public String toString() {
            return "<none>";
        }
    };

    private final LegacyZen zen;
    private final String version;
    private final String path;
    private final boolean ignoreBracketErrors;
    private final Context cx;
    private final Scriptable scope;
    private final Set<String> warned = new HashSet<>();
    private int recipes;
    private int functions;
    /** Set for a call of a handed-over function: what that call asks for goes here, not into the finished run's changes. */
    private ZenChanges detached;

    Z(LegacyZen zen, String version, String path, boolean ignoreBracketErrors, Context cx, Scriptable scope) {
        this.zen = zen;
        this.version = version;
        this.path = path;
        this.ignoreBracketErrors = ignoreBracketErrors;
        this.cx = cx;
        this.scope = scope;
    }

    // ------------------------------------------------------------------ accessors for the values

    ZenHost host() {
        return zen.host();
    }

    ZenChanges changes() {
        return detached != null ? detached : zen.changes();
    }

    /** A runtime for calling a function {@code h} of this run later, with a context of the calling thread. */
    static Z detached(LegacyZen zen, ZenChanges.Handed h, Context cx) {
        Z z = new Z(zen, h.version(), h.path(), h.ignoreBracketErrors(), cx, h.scope());
        z.detached = new ZenChanges();
        return z;
    }

    /**
     * Keeps a script function to be called from a native hook and returns its key ({@code <version>/<path>#<n>}: the n-th function this
     * file handed over, the same in the server's run and a client's run of the same files); null when {@code f} is no script function.
     */
    String function(String kind, Object f) {
        Object fn = norm(f);
        if (!(fn instanceof Function function)) return null;
        String key = version + "/" + path + "#" + (++functions);
        changes().functions.put(key, new ZenChanges.Handed(kind, function, version, path, ignoreBracketErrors, scope));
        return key;
    }

    String version() {
        return version;
    }

    String path() {
        return path;
    }

    boolean ignoreBracketErrors() {
        return ignoreBracketErrors;
    }

    int nextRecipe() {
        return ++recipes;
    }

    void warnOnce(String message) {
        if (warned.add(message)) host().log("warn", version + "/" + path + ": " + message);
    }

    void error(String message) {
        changes().errors.add(version + "/" + path + ": " + message);
        host().log("error", version + "/" + path + ": " + message);
    }

    // ------------------------------------------------------------------ the output contract

    /** {@code <...>}: an item, ore entry, liquid or another bracket kind (kept as an unresolved path). */
    public Object bracket(String raw) {
        String inner = raw == null ? "" : raw.strip();
        changes().count("bracket");
        String lower = inner.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("liquid:") || lower.startsWith("fluid:")) {
            String name = inner.substring(inner.indexOf(':') + 1);
            if (!host().liquidExists(name) && !ignoreBracketErrors) warnOnce("unknown liquid <" + inner + ">");
            return new ZLiquid(name, 1);
        }
        if (lower.startsWith("entity:")) return new ZEntity(inner.substring(inner.indexOf(':') + 1));
        if (lower.startsWith("enchantment:")) return ZEnchantment.of(this, inner.substring(inner.indexOf(':') + 1));
        ScriptParser.Value v = ScriptParser.bracketValue(inner);
        if (v instanceof ScriptParser.Ore o) return new ZOre(o.name(), 1);
        if (v instanceof ScriptParser.Item i) {
            ZItem item = ZItem.of(version, i.name(), i.meta());
            if (!ignoreBracketErrors && host().modernItemId(version, i.name(), i.meta()) == null) warnOnce("unknown item <" + inner + ">");
            return item;
        }
        changes().unresolved("<" + (inner.contains(":") ? inner.substring(0, inner.indexOf(':')) : inner) + ":...> bracket");
        if (!ignoreBracketErrors) warnOnce("bracket <" + inner + "> is not supported");
        return new ZPath.Unknown("<" + inner + ">");
    }

    /** A global name: {@code recipes}, {@code oreDict}, ..., a script global, {@code mods}/{@code scripts} paths. */
    public Object global(String name) {
        if (zen.globals().containsKey(name)) return zen.globals().get(name);
        Object g = ZGlobals.get(name);
        if (g != null) return g;
        if (name.equals("Math")) return new ZPath.ClassRef("Math", Math.class, version);
        Object r = resolvePath(name);
        return r != NONE ? r : new ZPath(name);
    }

    @RemapForJS("import")
    public Object importPath(String dotted) {
        Object r = resolvePath(dotted);
        return r != NONE ? r : new ZPath(dotted);
    }

    public Object get(Object target, String name) {
        Object t = norm(target);
        changes().count(typeOf(t) + "." + name + " (read)");
        Object r = member(t, name);
        if (r == NONE) return unresolved(typeOf(t) + "." + name);
        return r;
    }

    public Object set(Object target, String name, Object value) {
        Object t = norm(target);
        Object v = norm(value);
        if (t instanceof Scriptable s && !(t instanceof List<?>)) {
            ScriptableObject.putProperty(s, name, wrap(v), cx);
            return v;
        }
        if (t instanceof ZenObject zo && zo.zset(this, name, v)) return v;
        if (t instanceof ZItem item && ITEM_PROPERTIES.contains(name)) {
            // the item's default components (ZenProperties applies them at startup, when NeoForge builds the defaults)
            changes().properties.add(new ZenChanges.Property(version, item.name, item.meta, name, v));
            return v;
        }
        if (t instanceof ZItem item && name.equals("hardness")) {
            // CraftTweaker set it on the live block; a block the layer hosts reads its legacy hardness again (ScriptLegacyProperties)
            if (host().legacyBlock(version, item.name)) changes().legacyProperties.add(new ZenChanges.LegacyProperty("block", version, item.name, name, v));
            else changes().loss(typeOf(t) + ".hardness assignment on a vanilla or native block (built with its hardness; only legacy-hosted blocks read it again)");
            return v;
        }
        if (t instanceof ZLiquid liquid && dev.modding.legacyconnector.core.scripts.ScriptLegacyProperties.FLUID.contains(name)) {
            if (host().legacyFluid(version, liquid.name())) changes().legacyProperties.add(new ZenChanges.LegacyProperty("fluid", version, liquid.name(), name, v));
            else changes().loss(typeOf(t) + "." + name + " assignment on a vanilla or native fluid (its fluid type is built with it; only legacy-hosted fluids read it again)");
            return v;
        }
        if ((t instanceof ZItem || t instanceof ZLiquid) && PROPERTY_CHANGES.contains(name)) {
            // block hardness, resistance and light, fluid temperature, density and the rest: fixed in the block's and fluid type's
            // properties when they are constructed, and no NeoForge event changes them afterwards
            changes().loss(typeOf(t) + "." + name + " assignment (block and fluid properties are fixed at construction)");
            return v;
        }
        if (t instanceof Map<?, ?> m) {
            @SuppressWarnings("unchecked") Map<Object, Object> mm = (Map<Object, Object>) m;
            mm.put(name, v);
            return v;
        }
        if (t instanceof ZPath.ClassRef c && JavaMembers.set(this, null, c.type(), name, v)) return v;
        if (t != null && !(t instanceof ZenObject) && JavaMembers.set(this, t, t.getClass(), name, v)) return v;
        unresolved(typeOf(t) + "." + name + " (assignment)");
        return v;
    }

    /** Item properties scripts set that become default components. */
    static final java.util.Set<String> ITEM_PROPERTIES = java.util.Set.of("maxStackSize", "maxDamage", "displayName");

    private static final java.util.Set<String> PROPERTY_CHANGES = java.util.Set.of("maxStackSize", "maxDamage", "displayName", "hardness",
            "blastResistance", "resistance", "lightValue", "temperature", "luminosity", "density", "viscosity", "gaseous", "rarity",
            "burnTime", "creativeTab");

    public Object call(Object target, String name, Object args) {
        Object t = norm(target);
        List<Object> a = args(args);
        if (t instanceof ZPath p) {
            String full = p.path() + "." + name;
            changes().count(kindOf(full));
            Object r = resolvePath(full);
            if (r instanceof Function || r instanceof ZenObject.Callable) return invoke(r, a);
            Class<?> type = ZenAddons.find(version, p.path());
            if (type != null) return addonCall(new ZPath.ClassRef(p.path(), type, version), name, a);
            return unresolved(full);
        }
        if (t instanceof ZPath.ClassRef c) {
            changes().count(kindOf(c.zenName() + "." + name));
            return addonCall(c, name, a);
        }
        if (t instanceof ZPath.Unknown u) return u;
        changes().count(typeOf(t) + "." + name);
        if (t == null) return unresolved("null." + name + "()");
        if (t instanceof ZenObject zo) {
            Object r = zo.zcall(this, name, a);
            if (r == NONE) r = expansionCall(zo, name, a);
            return r == NONE ? unresolved(zo.typeName() + "." + name + "()") : r;
        }
        if (t instanceof Scriptable s && !(t instanceof List<?>)) {
            Object fn = ScriptableObject.getProperty(s, name, cx);
            if (fn instanceof Function f) return norm(f.call(cx, scope, s, wrapAll(a)));
            Object d = dataCall(t, name, a);
            return d == NONE ? unresolved(typeOf(t) + "." + name + "()") : d;
        }
        Object r = JavaMembers.call(this, t, t.getClass(), name, a);
        if (r == NONE) r = dataCall(t, name, a);
        return r == NONE ? unresolved(typeOf(t) + "." + name + "()") : r;
    }

    /** IData's methods ({@code asMap}, {@code asString}, {@code memberGet}, ...) on a plain map, list, string or number: in ZenScript
     *  those convert to IData implicitly. */
    private Object dataCall(Object t, String name, List<Object> a) {
        if (!(t instanceof Map<?, ?> || t instanceof List<?> || t instanceof String || t instanceof Number || t instanceof Boolean)) return NONE;
        return ZData.of(t).zcall(this, name, a);
    }

    public Object invoke(Object fn, Object args) {
        Object f = norm(fn);
        List<Object> a = args(args);
        if (f instanceof ZPath p) {
            Object r = resolvePath(p.path());
            if (r == NONE) return unresolved(p.path() + "()");
            f = r;
        }
        if (f instanceof Function fun) return norm(fun.call(cx, scope, scope, wrapAll(a)));
        if (f instanceof ZenObject.Callable c) return c.zinvoke(this, a);
        return unresolved(typeOf(f) + "()");
    }

    public Object index(Object target, Object key) {
        Object t = norm(target);
        Object k = norm(key);
        if (t instanceof List<?> l) {
            int i = toInt(k);
            if (i < 0 || i >= l.size()) {
                error("index " + i + " is outside an array of " + l.size());
                return null;
            }
            return norm(l.get(i));
        }
        if (t != null && t.getClass().isArray()) return norm(Array.get(t, toInt(k)));
        if (t instanceof ZenObject zo) {
            Object r = zo.zindex(this, k);
            return r == NONE ? unresolved(zo.typeName() + "[" + str(k) + "]") : r;
        }
        if (t instanceof Scriptable s) return norm(ScriptableObject.getProperty(s, str(k), cx));
        if (t instanceof Map<?, ?> m) return norm(m.get(key(k)));
        if (t instanceof String s) return String.valueOf(s.charAt(toInt(k)));
        return unresolved(typeOf(t) + "[]");
    }

    public Object setIndex(Object target, Object key, Object value) {
        Object t = norm(target);
        Object k = norm(key);
        Object v = norm(value);
        if (t instanceof List<?> l && t instanceof Scriptable s) {
            // a script array (Rhino's NativeArray is a read-only List): written as JavaScript writes it
            int i = toInt(k);
            if (i >= 0 && i < l.size()) ScriptableObject.putProperty(s, i, wrap(v), cx);
            else error("index " + i + " is outside an array of " + l.size());
            return v;
        }
        if (t instanceof List<?> l) {
            @SuppressWarnings("unchecked") List<Object> ll = (List<Object>) l;
            int i = toInt(k);
            if (i >= 0 && i < ll.size()) ll.set(i, v);
            else error("index " + i + " is outside an array of " + ll.size());
            return v;
        }
        if (t instanceof Scriptable s) {
            ScriptableObject.putProperty(s, str(k), wrap(v), cx);
            return v;
        }
        if (t instanceof Map<?, ?> m) {
            @SuppressWarnings("unchecked") Map<Object, Object> mm = (Map<Object, Object>) m;
            mm.put(key(k), v);
            return v;
        }
        if (t instanceof ZData d && d.value instanceof Map<?, ?> m) {
            @SuppressWarnings("unchecked") Map<Object, Object> mm = (Map<Object, Object>) m;
            mm.put(key(k), ZData.unwrap(v));
            return v;
        }
        unresolved(typeOf(t) + "[] (assignment)");
        return v;
    }

    /** Every binary operator ({@code &&} and {@code ||} stay native JavaScript). */
    public Object op(String op, Object left, Object right) {
        Object a = norm(left);
        Object b = norm(right);
        changes().count("operator " + op + " (" + typeOf(a) + ", " + (op.equals("instanceof") ? str(b) : typeOf(b)) + ")");
        switch (op) {
            case "instanceof" -> {
                return isInstance(a, str(b));
            }
            case ".." -> {
                List<Object> out = new ArrayList<>();
                for (long i = toLong(a), end = toLong(b); i < end; i++) out.add((int) i);
                return out;
            }
            case "==" -> {
                return equal(a, b);
            }
            case "!=" -> {
                return !equal(a, b);
            }
            case "in", "has" -> {
                return contains(a, b);
            }
            default -> {
                // handled below
            }
        }
        if (a instanceof ZenObject za) {
            Object r = za.zop(this, op, b);
            if (r != NONE) return r;
        }
        if (b instanceof ZenObject zb) {
            Object r = zb.zopRight(this, op, a);
            if (r != NONE) return r;
        }
        switch (op) {
            case "~" -> {
                if (a instanceof List<?> l) return concat(l, b);
                return str(a) + str(b);
            }
            case "+" -> {
                if (a instanceof String || b instanceof String) return str(a) + str(b);
                if (a instanceof List<?> l) return concat(l, b);
                if (a instanceof Map<?, ?> m && b instanceof Map<?, ?> m2) {
                    Map<Object, Object> out = new LinkedHashMap<>(m);
                    out.putAll(m2);
                    return out;
                }
            }
            case "<", ">", "<=", ">=" -> {
                int c;
                if (isNumber(a) && isNumber(b)) c = Double.compare(toDouble(a), toDouble(b));
                else if (a instanceof String sa && b instanceof String sb) c = sa.compareTo(sb);
                else return unresolved(typeOf(a) + " " + op + " " + typeOf(b));
                return switch (op) {
                    case "<" -> c < 0;
                    case ">" -> c > 0;
                    case "<=" -> c <= 0;
                    default -> c >= 0;
                };
            }
            case "|", "&", "^" -> {
                if (a instanceof Boolean x && b instanceof Boolean y) {
                    return switch (op) {
                        case "|" -> x | y;
                        case "&" -> x & y;
                        default -> x ^ y;
                    };
                }
                if (isNumber(a) && isNumber(b)) {
                    long x = toLong(a), y = toLong(b);
                    long r = op.equals("|") ? x | y : op.equals("&") ? x & y : x ^ y;
                    return a instanceof Long || b instanceof Long ? (Object) r : (Object) (int) r;
                }
            }
            default -> {
                // arithmetic below
            }
        }
        Object r = arithmetic(op, a, b);
        return r != NONE ? r : unresolved(typeOf(a) + " " + op + " " + typeOf(b));
    }

    public Object op1(String op, Object value) {
        Object a = norm(value);
        changes().count("operator unary " + op + " (" + typeOf(a) + ")");
        if (op.equals("!")) return !truthy(a);
        if (op.equals("-") && isNumber(a)) {
            if (a instanceof Long l) return -l;
            if (isIntegral(a)) return -toInt(a);
            return floating(-toDouble(a));
        }
        if (op.equals("~") && isNumber(a)) return ~toInt(a);
        return unresolved(op + typeOf(a));
    }

    public boolean truthy(Object value) {
        return truthyStatic(norm(value));
    }

    /** {@code value as type}, also used for typed declarations. */
    public Object cast(Object value, String type) {
        Object v = norm(value);
        String t = simpleType(type);
        changes().count("cast " + typeOf(v) + " as " + t);
        if (t.endsWith("[]")) {
            String element = t.substring(0, t.length() - 2);
            List<Object> out = new ArrayList<>();
            if (v == null) return null;
            for (Object o : iterate(v)) out.add(cast(o, element));
            return out;
        }
        if (t.endsWith("]") && t.contains("[")) return v; // an associative array
        switch (t) {
            case "int", "short", "byte" -> {
                return v == null ? 0 : toInt(v);
            }
            case "long" -> {
                return v == null ? 0L : toLong(v);
            }
            case "float", "double" -> {
                return v == null ? 0f : floating(toDouble(v));
            }
            case "string" -> {
                return v == null ? null : str(v);
            }
            case "bool" -> {
                if (v instanceof String s) return Boolean.parseBoolean(s.trim());
                if (v instanceof ZData d) return Z.truthyStatic(d.zcall(this, "asBool", List.of()));
                return truthyStatic(v);
            }
            case "IData" -> {
                return v == null ? null : ZData.of(v);
            }
            default -> {
                if (v instanceof ZData d && (t.equals("IItemStack") || t.equals("IIngredient"))) return v;
                return v;
            }
        }
    }

    /** A map literal: pairs of key and value. */
    public Object map(Object entries) {
        Map<Object, Object> out = new LinkedHashMap<>();
        for (Object e : args(entries)) {
            List<Object> pair = args(e);
            if (pair.size() >= 2) out.put(key(pair.get(0)), pair.get(1));
        }
        return out;
    }

    /** {@code for x in v}: the values of an array, the keys of a map, the items of an ore entry. */
    public Object iter(Object value) {
        return iterate(norm(value));
    }

    /** {@code for k, v in value}: index or key, and value. */
    public Object entries(Object value) {
        Object v = norm(value);
        List<Object> out = new ArrayList<>();
        if (v instanceof ZData d) v = d.value instanceof Map<?, ?> || d.value instanceof List<?> ? d.zcall(this,
                d.value instanceof Map<?, ?> ? "asMap" : "asList", List.of()) : null;
        if (v instanceof Map<?, ?> m && !(v instanceof Scriptable)) {
            for (var e : m.entrySet()) out.add(new ArrayList<>(java.util.Arrays.asList(e.getKey(), norm(e.getValue()))));
            return out;
        }
        int i = 0;
        for (Object o : iterate(v)) out.add(new ArrayList<>(java.util.Arrays.asList(i++, o)));
        return out;
    }

    /** A file's static, function or zenClass, readable from other files as {@code scripts.<file>.<name>}. */
    public void setStatic(String rel, String name, Object value) {
        zen.statics().put(staticsKey(rel) + "." + name, norm(value));
    }

    public void setGlobal(String name, Object value) {
        zen.globals().put(name, norm(value));
    }

    /** A statement the translator could not express: reported once per file and line; gives a value every operation accepts. */
    public Object unsupported(String text, Object line) {
        String where = version + "/" + path + ":" + toInt(line);
        String entry = where + ": " + text;
        if (warned.add(entry)) {
            changes().unsupported.add(entry);
            host().log("warn", where + ": not translated: " + text);
        }
        return new ZPath.Unknown(text);
    }

    /** A whole float literal ({@code 2.0}, {@code 5f}): stays a float, so it divides as a float. */
    @RemapForJS("float")
    public Object toFloat(Object value) {
        return Float.valueOf((float) toDouble(norm(value)));
    }

    // ------------------------------------------------------------------ members

    private Object member(Object t, String name) {
        if (t == null) return NONE;
        if (t instanceof ZPath p) {
            String full = p.path() + "." + name;
            Object r = resolvePath(full);
            return r != NONE ? r : new ZPath(full);
        }
        if (t instanceof ZPath.ClassRef c) return JavaMembers.get(this, null, c.type(), name);
        if (t instanceof ZenObject zo) {
            Object r = zo.zget(this, name);
            if (r == NONE) r = expansionGet(zo, name);
            return r;
        }
        if (t instanceof List<?> l) {
            return switch (name) {
                case "length", "size" -> l.size();
                case "isEmpty", "empty" -> l.isEmpty();
                default -> NONE;
            };
        }
        if (t instanceof Scriptable s) {
            Object r = ScriptableObject.getProperty(s, name, cx);
            return r == Scriptable.NOT_FOUND ? NONE : norm(r);
        }
        if (t instanceof Map<?, ?> m) {
            if (m.containsKey(name)) return norm(m.get(name));
            return switch (name) {
                case "length", "size" -> m.size();
                case "keys", "keySet" -> new ArrayList<>(m.keySet());
                case "values", "valueSet" -> new ArrayList<>(m.values());
                case "entrySet" -> entries(m);
                default -> NONE;
            };
        }
        if (t.getClass().isArray() && name.equals("length")) return Array.getLength(t);
        if (t instanceof String s && name.equals("length")) return s.length();
        return JavaMembers.get(this, t, t.getClass(), name);
    }

    private Object expansionGet(ZenObject target, String name) {
        if (zen.quiet()) return NONE;
        for (Class<?> c : ZenAddons.expansions(version, target.typeName())) {
            Object r = JavaMembers.callExpansion(this, c, target, name, List.of(), true);
            if (r != NONE) return r;
        }
        return NONE;
    }

    private Object expansionCall(ZenObject target, String name, List<Object> args) {
        if (zen.quiet()) return NONE;
        for (Class<?> c : ZenAddons.expansions(version, target.typeName())) {
            Object r = JavaMembers.callExpansion(this, c, target, name, args, false);
            if (r != NONE) return r;
        }
        return NONE;
    }

    private final Set<String> skippedAddons = new HashSet<>();

    private Object addonCall(ZPath.ClassRef c, String name, List<Object> args) {
        if (zen.quiet() && c.type() != Math.class) return null; // the startup pass reads item properties only

        // CraftTweaker 4 actions have no undo: a reload keeps the first run's add-on changes instead of applying them twice
        if (version.startsWith("1.12") && zen.run() > 1 && c.type() != Math.class) {
            if (skippedAddons.add(c.zenName())) {
                host().log("info", version + "/" + path + ": " + c.zenName() + " calls ran on the first script load only (CraftTweaker 4 "
                        + "add-on actions cannot be undone)");
            }
            return null;
        }
        Object r = JavaMembers.call(this, null, c.type(), name, args);
        return r == NONE ? unresolved(c.zenName() + "." + name + "() with these arguments") : r;
    }

    /** {@code scripts.<file>.<name>} statics, then {@code mods.*} add-on classes. */
    Object resolvePath(String dotted) {
        if (zen.statics().containsKey(dotted)) return zen.statics().get(dotted);
        if (dotted.startsWith("scripts.")) return NONE;
        Class<?> type = ZenAddons.find(version, dotted);
        return type != null ? new ZPath.ClassRef(dotted, type, version) : NONE;
    }

    private static String staticsKey(String rel) {
        String r = rel.replace('\\', '/');
        if (r.endsWith(".zs")) r = r.substring(0, r.length() - 3);
        return "scripts." + r.replace('/', '.');
    }

    private Object unresolved(String what) {
        changes().unresolved(what);
        warnOnce(what + " is not available to translated scripts");
        return new ZPath.Unknown(what);
    }

    /** The report kind of a call on a path: {@code mods.<mod>.<Class>.<method>}. */
    private static String kindOf(String full) {
        return full;
    }

    // ------------------------------------------------------------------ JavaScript interop

    /** Calls a script function (a lambda or a {@code scripts.x.fn} static) with plain Java arguments. */
    Object callFunction(Function f, List<Object> args) {
        return norm(f.call(cx, scope, scope, wrapAll(args)));
    }

    private Object[] wrapAll(List<Object> args) {
        Object[] out = new Object[args.size()];
        for (int i = 0; i < out.length; i++) out[i] = wrap(args.get(i));
        return out;
    }

    private Object wrap(Object v) {
        if (v == null || v instanceof String || v instanceof Boolean || v instanceof Scriptable) return v;
        if (v instanceof Number n) return n;
        return cx == null ? v : Context.javaToJS(cx, v, scope);
    }

    /** The elements of a script array (a JavaScript array or a Java list) with wrappers removed. */
    static List<Object> args(Object arr) {
        Object a = norm(arr);
        List<Object> out = new ArrayList<>();
        if (a instanceof List<?> l) {
            for (Object o : l) out.add(norm(o));
        } else if (a != null && a.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(a); i++) out.add(norm(Array.get(a, i)));
        } else if (a != null) {
            out.add(a);
        }
        return out;
    }

    /** A value with Rhino's wrappers removed: Java objects unwrapped, JavaScript strings as {@link String}, undefined as null. */
    static Object norm(Object v) {
        if (v instanceof Wrapper w) v = w.unwrap();
        if (v == null || Undefined.isUndefined(v)) return null;
        if (v instanceof CharSequence cs && !(v instanceof String)) return cs.toString();
        return v;
    }

    // ------------------------------------------------------------------ values

    static boolean isNumber(Object v) {
        return v instanceof Number;
    }

    /** Integral: an integer type, or a whole {@link Double} from a JavaScript literal or arithmetic ({@link Float} is floating). */
    static boolean isIntegral(Object v) {
        if (v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte) return true;
        return v instanceof Double d && d == Math.rint(d) && !d.isInfinite();
    }

    static int toInt(Object v) {
        v = norm(v);
        if (v instanceof Number n) return n instanceof Double || n instanceof Float ? (int) n.doubleValue() : n.intValue();
        if (v instanceof Boolean b) return b ? 1 : 0;
        if (v instanceof String s) {
            try {
                return (int) Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        if (v instanceof ZData d) return toInt(d.value);
        return 0;
    }

    static long toLong(Object v) {
        v = norm(v);
        if (v instanceof Number n) return n instanceof Double || n instanceof Float ? (long) n.doubleValue() : n.longValue();
        if (v instanceof ZData d) return toLong(d.value);
        return toInt(v);
    }

    static double toDouble(Object v) {
        v = norm(v);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof Boolean b) return b ? 1 : 0;
        if (v instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        if (v instanceof ZData d) return toDouble(d.value);
        return 0;
    }

    /** A floating result: a {@link Float} when whole (so it stays floating), else a {@link Double}. */
    static Object floating(double d) {
        if (d == Math.rint(d) && Math.abs(d) <= (1 << 24)) return (float) d;
        return d;
    }

    static Object arithmetic(String op, Object a, Object b) {
        if (!isNumber(a) || !isNumber(b)) return NONE;
        if (isIntegral(a) && isIntegral(b)) {
            boolean wide = a instanceof Long || b instanceof Long;
            long x = toLong(a), y = toLong(b);
            long r;
            switch (op) {
                case "+" -> r = x + y;
                case "-" -> r = x - y;
                case "*" -> r = x * y;
                case "/" -> {
                    if (y == 0) return 0;
                    r = x / y;
                }
                case "%" -> {
                    if (y == 0) return 0;
                    r = x % y;
                }
                default -> {
                    return NONE;
                }
            }
            return wide ? (Object) r : (Object) (int) r;
        }
        double x = toDouble(a), y = toDouble(b);
        return switch (op) {
            case "+" -> floating(x + y);
            case "-" -> floating(x - y);
            case "*" -> floating(x * y);
            case "/" -> floating(x / y);
            case "%" -> floating(x % y);
            default -> NONE;
        };
    }

    /** The text of a value as ZenScript prints it ({@code 5}, {@code 2.0}, {@code <minecraft:stick>}). */
    static String str(Object v) {
        v = norm(v);
        if (v == null) return "null";
        if (v instanceof Double d) return d == Math.rint(d) && !d.isInfinite() && Math.abs(d) < 1e15 ? Long.toString(d.longValue()) : d.toString();
        if (v instanceof List<?> l) {
            StringBuilder sb = new StringBuilder("[");
            for (Object o : l) sb.append(sb.length() > 1 ? ", " : "").append(str(o));
            return sb.append(']').toString();
        }
        return v.toString();
    }

    /** A map key: plain strings, whole numbers as {@link Integer}. */
    static Object key(Object k) {
        k = norm(k);
        if (k instanceof Double d && d == Math.rint(d) && Math.abs(d) < Integer.MAX_VALUE) return d.intValue();
        if (k instanceof Float f && f == Math.rint(f)) return f.intValue();
        return k;
    }

    static boolean truthyStatic(Object v) {
        v = norm(v);
        if (v == null || v instanceof ZPath.Unknown) return false;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0;
        return true;
    }

    /** The elements a value holds: arrays, lists, map keys, ore items, alternatives. */
    static List<Object> flatten(Object v) {
        v = norm(v);
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object o : l) out.add(norm(o));
            return out;
        }
        if (v instanceof ZOr or) return new ArrayList<>(or.options());
        List<Object> out = new ArrayList<>();
        if (v != null) out.add(v);
        return out;
    }

    private List<Object> iterate(Object v) {
        List<Object> out = new ArrayList<>();
        if (v == null || v instanceof ZPath.Unknown) return out;
        if (v instanceof List<?> l) {
            for (Object o : l) out.add(norm(o));
        } else if (v.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(v); i++) out.add(norm(Array.get(v, i)));
        } else if (v instanceof ZData d) {
            if (d.value instanceof List<?> || d.value instanceof Map<?, ?>) {
                Object x = d.zcall(this, d.value instanceof List<?> ? "asList" : "asMap", List.of());
                return iterate(x instanceof Map<?, ?> m ? new ArrayList<>(m.keySet()) : x);
            }
        } else if (v instanceof Map<?, ?> m) {
            out.addAll(m.keySet());
        } else if (v instanceof ZOre ore) {
            out.addAll(ore.items(this));
        } else if (v instanceof ZGlobals.OreDict) {
            // for entry in oreDict: every ore dictionary entry
            for (String name : host().oreNames(version)) out.add(new ZOre(name, 1));
        } else if (v instanceof ZOr or) {
            out.addAll(or.options());
        } else if (v instanceof ZGlobals.LoadedMods mods) {
            out.addAll(mods.all(this));
        } else if (v instanceof Iterable<?> it) {
            for (Object o : it) out.add(norm(o));
        } else if (v instanceof ZenObject zo) {
            Object items = zo.zget(this, "items");
            if (items instanceof List<?> l) out.addAll(l);
            else unresolved("for ... in " + zo.typeName());
        } else {
            unresolved("for ... in " + typeOf(v));
        }
        return out;
    }

    private static List<Object> concat(List<?> l, Object b) {
        List<Object> out = new ArrayList<>(l);
        if (b instanceof Collection<?> c) out.addAll(c);
        else out.add(b);
        return out;
    }

    private boolean equal(Object a, Object b) {
        if (a == null || b == null) return a == b || a instanceof ZPath.Unknown || b instanceof ZPath.Unknown;
        if (isNumber(a) && isNumber(b)) return toDouble(a) == toDouble(b);
        if (a instanceof ZenObject za) {
            Object r = za.zop(this, "==", b);
            if (r instanceof Boolean x) return x;
        }
        return Objects.equals(a, b) || a instanceof String && b instanceof String && a.equals(b);
    }

    /** {@code a in b} / {@code a has b}: ZenScript reads both as "a contains b" ({@code loadedMods in "x"}, {@code <ore:x> has item}). */
    private boolean contains(Object a, Object b) {
        if (a instanceof ZenObject za) {
            Object r = za.zop(this, "in", b);
            if (r != NONE) return truthyStatic(r);
        }
        if (a instanceof String s) return b != null && s.contains(str(b));
        if (a instanceof List<?> l) {
            for (Object o : l) if (equal(norm(o), b)) return true;
            return false;
        }
        if (a instanceof Map<?, ?> m) return m.containsKey(key(b));
        unresolved(typeOf(a) + " in " + typeOf(b));
        return false;
    }

    private boolean isInstance(Object v, String type) {
        String t = simpleType(type);
        if (v == null) return false;
        if (t.endsWith("[]")) return v instanceof List<?> || v.getClass().isArray();
        return switch (t) {
            case "string" -> v instanceof String;
            case "int", "long", "short", "byte" -> isIntegral(v);
            case "float", "double" -> isNumber(v);
            case "bool" -> v instanceof Boolean;
            case "IItemStack" -> v instanceof ZItem;
            case "IOreDictEntry" -> v instanceof ZOre;
            case "ILiquidStack" -> v instanceof ZLiquid;
            case "IIngredient" -> v instanceof ZItem || v instanceof ZOre || v instanceof ZOr || v instanceof ZLiquid;
            case "IData" -> v instanceof ZData || v instanceof Map<?, ?> || v instanceof String || isNumber(v);
            case "WeightedItemStack" -> v instanceof ZItem.Weighted;
            default -> v instanceof ZenObject zo && (simpleType(zo.typeName()).equals(t) || zo.zinstance(t)) || instanceOfScriptClass(v, t);
        };
    }

    /** {@code x instanceof C} for a zenClass {@code C} of a script: the object's prototype chain holds {@code C.prototype}. */
    private boolean instanceOfScriptClass(Object v, String className) {
        if (!(v instanceof Scriptable s)) return false;
        for (var e : zen.statics().entrySet()) {
            if (!e.getKey().endsWith("." + className) || !(e.getValue() instanceof Function f)) continue;
            Object proto = ScriptableObject.getProperty(f, "prototype", cx);
            for (Scriptable p = s.getPrototype(cx); p != null; p = p.getPrototype(cx)) if (p == proto) return true;
        }
        return false;
    }

    private static String simpleType(String type) {
        String t = type == null ? "" : type.trim();
        int lt = t.indexOf('[');
        String base = lt < 0 ? t : t.substring(0, lt);
        String rest = lt < 0 ? "" : t.substring(lt);
        int dot = base.lastIndexOf('.');
        return (dot < 0 ? base : base.substring(dot + 1)) + rest;
    }

    static String typeOf(Object v) {
        v = norm(v);
        if (v == null) return "null";
        if (v instanceof ZenObject zo) return zo.typeName();
        if (v instanceof String) return "string";
        if (v instanceof Boolean) return "bool";
        if (v instanceof Number) return isIntegral(v) ? "int" : "float";
        if (v instanceof List<?>) return "array";
        if (v instanceof Function) return "function";
        if (v instanceof Map<?, ?>) return "map";
        if (v instanceof Scriptable) return "object";
        return v.getClass().getSimpleName();
    }
}

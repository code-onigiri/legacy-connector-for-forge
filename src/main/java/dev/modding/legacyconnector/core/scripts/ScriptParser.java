package dev.modding.legacyconnector.core.scripts;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small parser for the recipe statements of legacy pack scripts: MineTweaker 3 / CraftTweaker 4 ZenScript and GroovyScript. Both are
 * statement lists of call chains on brackets, identifiers, lists and literals; the parser reads exactly that subset (variables,
 * {@code <mod:item:meta>} and {@code <ore:name>} brackets, {@code item('mod:name', meta)}, {@code ore('name')}, {@code * count},
 * {@code a | b} alternatives, lists, Groovy maps, strings, numbers, member calls). Control flow, functions and arithmetic are not
 * recipe data: such a statement is reported as unsupported with its file and line, and the rest of the script still applies.
 */
public final class ScriptParser {
    /** A parsed value. Public for the KubeJS runtime ({@code compat/kubejs}), which builds its recipes from these values too. */
    public sealed interface Value permits Item, Ore, ListV, MapV, Str, Num, Null, Alt, Call, Ref, Unknown, Tagged, Liquid, Conditioned {}
    /** {@code mod:name}, meta (-1 = any), count, from a bracket or item(...). */
    public record Item(String name, int meta, int count) implements Value {
        Item withCount(int n) { return new Item(name, meta, n); }
    }
    public record Ore(String name, int count) implements Value {}
    public record ListV(List<Value> items) implements Value {}
    public record MapV(Map<String, Value> entries) implements Value {}
    public record Str(String text) implements Value {}
    public record Num(double value) implements Value {}
    public record Null() implements Value {}
    public record Alt(List<Value> options) implements Value {}
    /** {@code target.name(args)}; target null for a bare call. */
    public record Call(Value target, String name, List<Value> args) implements Value {}
    /** An identifier or member path not bound to a variable ({@code recipes}, {@code furnace}, {@code mods.x}). */
    public record Ref(String path) implements Value {}
    public record Unknown(String text) implements Value {}
    /** An item with a legacy data tag (maps, lists, strings, numbers): as an ingredient it needs those components, as a result it gets them. */
    public record Tagged(Item item, Map<String, Object> tag) implements Value {}
    /** A liquid by its legacy name and amount (mB): as an ingredient, any container holding at least that much of it. */
    public record Liquid(String name, int amount) implements Value {}
    /**
     * An ingredient with CraftTweaker's conditions and what crafting leaves in its slot. {@code minDamage}/{@code maxDamage}: -1 for none.
     * {@code remainder}: null (the item's own remainder), "keep" (reuse, giveBack), "none" (noReturn), "damage" ({@code damage} points,
     * transformDamage), "replace" ({@code replaceWith}, transformReplace) or "function" (a script transformer, {@code transform}: its key in
     * {@code ScriptFunctions}; the runtime knows whether it is the old {@code transform} that was handed the player). {@code conditions}: keys of
     * script conditions ({@code only}, {@code condition}) the stack must also pass.
     */
    public record Conditioned(Value base, int minDamage, int maxDamage, String remainder, int damage, Value replaceWith, List<String> conditions,
                              String transform) implements Value {
        public Conditioned(Value base, int minDamage, int maxDamage, String remainder, int damage, Value replaceWith) {
            this(base, minDamage, maxDamage, remainder, damage, replaceWith, List.of(), null);
        }
    }

    /** One statement and where it starts. */
    record Statement(String text, int line) {}

    private final String src;
    private int pos;
    private final Map<String, Value> vars;

    private ScriptParser(String src, Map<String, Value> vars) {
        this.src = src;
        this.vars = vars;
    }

    /** The statements of a script, comments removed (ZenScript {@code #} and {@code //}, block comments). */
    static List<Statement> statements(String text, boolean groovy) {
        List<Statement> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int depth = 0, line = 1, start = 1;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') line++;
            if (quote != 0) {
                cur.append(c);
                if (c == '\\' && i + 1 < text.length()) cur.append(text.charAt(++i));
                else if (c == quote) quote = 0;
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                cur.append(c);
                continue;
            }
            if (c == '/' && i + 1 < text.length() && text.charAt(i + 1) == '/' || c == '#' && !groovy) {
                while (i < text.length() && text.charAt(i) != '\n') i++;
                if (i < text.length()) line++;
                if (groovy && depth == 0) start = flush(out, cur, start, line);
                else cur.append(' ');
                continue;
            }
            if (c == '/' && i + 1 < text.length() && text.charAt(i + 1) == '*') {
                int end = text.indexOf("*/", i + 2);
                String skipped = text.substring(i, end < 0 ? text.length() : end + 2);
                line += (int) skipped.chars().filter(ch -> ch == '\n').count();
                i = end < 0 ? text.length() : end + 1;
                cur.append(' ');
                continue;
            }
            if (c == '(' || c == '[' || c == '{') depth++;
            if (c == ')' || c == ']' || c == '}') depth = Math.max(0, depth - 1);
            if (c == ';' && depth == 0) {
                start = flush(out, cur, start, line);
                continue;
            }
            // Groovy ends a statement at a line break outside brackets unless the next line continues a chain (".x")
            if (groovy && c == '\n' && depth == 0) {
                int j = i + 1;
                while (j < text.length() && Character.isWhitespace(text.charAt(j))) j++;
                if (j < text.length() && text.charAt(j) == '.') continue;
                start = flush(out, cur, start, line);
                continue;
            }
            if (cur.length() == 0 && Character.isWhitespace(c)) {
                start = line;
                continue;
            }
            cur.append(c);
        }
        flush(out, cur, start, line);
        return out;
    }

    private static int flush(List<Statement> out, StringBuilder cur, int start, int line) {
        String s = cur.toString().strip();
        if (!s.isEmpty()) out.add(new Statement(s, start));
        cur.setLength(0);
        return line;
    }

    /** Parses one statement: a variable declaration (bound in {@code vars}, null returned) or an expression. */
    static Value parse(String statement, Map<String, Value> vars) {
        String s = statement.strip();
        var decl = java.util.regex.Pattern.compile("^(?:(?:static|global)\\s+)?(?:val|var|def|final)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*(?:as\\s+[^=]+)?=\\s*(.*)$",
                java.util.regex.Pattern.DOTALL).matcher(s);
        if (decl.matches()) {
            vars.put(decl.group(1), new ScriptParser(decl.group(2), vars).expression());
            return null;
        }
        if (s.startsWith("import ") || s.startsWith("#") || s.startsWith("package ")) return null;
        ScriptParser p = new ScriptParser(s, vars);
        Value v = p.expression();
        p.skipSpace();
        return p.pos < p.src.length() ? new Unknown(s) : v;
    }

    private Value expression() {
        Value first = term();
        List<Value> alts = null;
        while (true) {
            skipSpace();
            if (peek('|') && !src.startsWith("||", pos)) {
                pos++;
                if (alts == null) {
                    alts = new ArrayList<>();
                    alts.add(first);
                }
                alts.add(term());
            } else break;
        }
        return alts == null ? first : new Alt(alts);
    }

    private Value term() {
        Value v = postfix(primary());
        skipSpace();
        if (peek('*')) {
            pos++;
            Value n = postfix(primary());
            int count = n instanceof Num num ? (int) num.value() : 1;
            if (v instanceof Item i) return i.withCount(count);
            if (v instanceof Ore o) return new Ore(o.name(), count);
            return v;
        }
        return v;
    }

    private Value postfix(Value v) {
        while (true) {
            skipSpace();
            if (peek('.')) {
                pos++;
                String name = identifier();
                if (name == null) return new Unknown(src);
                skipSpace();
                if (peek('(')) {
                    List<Value> args = arguments('(', ')');
                    // ZenScript/Groovy modifiers that only refine matching: kept as the base value
                    if (v instanceof Item || v instanceof Ore) {
                        if (name.equals("withAmount") && !args.isEmpty() && args.get(0) instanceof Num n && v instanceof Item i) v = i.withCount((int) n.value());
                        else if (isModifier(name)) continue;
                        else v = new Call(v, name, args);
                    } else v = new Call(v, name, args);
                } else if (v instanceof Ref r) {
                    v = new Ref(r.path() + "." + name);
                } else if (isModifier(name)) {
                    // .anyDamage without parentheses
                } else {
                    v = new Call(v, name, List.of());
                }
            } else if (peek('(') && v instanceof Ref r) {
                v = new Call(null, r.path(), arguments('(', ')'));
            } else {
                return v;
            }
        }
    }

    private static boolean isModifier(String name) {
        return switch (name) {
            case "withTag", "onlyWithTag", "onlyDamaged", "anyDamage", "noReturn", "reuse", "transformDamage", "transformReplace",
                 "giveBack", "marked", "withDamage", "onlyDamageAtLeast", "onlyDamageAtMost", "withNbt", "noNbt", "whenNoNbt", "copy",
                 "withEmptyTag", "or", "anyMeta" -> true;
            default -> false;
        };
    }

    private Value primary() {
        skipSpace();
        if (pos >= src.length()) return new Null();
        char c = src.charAt(pos);
        if (c == '<') {
            int end = src.indexOf('>', pos);
            if (end < 0) return new Unknown(src);
            String inner = src.substring(pos + 1, end).strip();
            pos = end + 1;
            return bracket(inner);
        }
        if (c == '"' || c == '\'') return new Str(string());
        if (c == '[') return listOrMap();
        if (c == '(') {
            pos++;
            Value v = expression();
            skipSpace();
            if (peek(')')) pos++;
            return v;
        }
        if (Character.isDigit(c) || c == '-' && pos + 1 < src.length() && Character.isDigit(src.charAt(pos + 1))) return number();
        String id = identifier();
        if (id == null) {
            pos = src.length();
            return new Unknown(src);
        }
        if (id.equals("null")) return new Null();
        if (id.equals("true")) return new Num(1);
        if (id.equals("false")) return new Num(0);
        skipSpace();
        if ((id.equals("item") || id.equals("ore") || id.equals("metaitem")) && peek('(')) {
            List<Value> args = arguments('(', ')');
            String first = !args.isEmpty() && args.get(0) instanceof Str s ? s.text() : "";
            if (id.equals("ore")) return new Ore(first, 1);
            int meta = args.size() > 1 && args.get(1) instanceof Num n ? (int) n.value() : -2;
            return item(first, meta);
        }
        Value bound = vars.get(id);
        return bound != null ? bound : new Ref(id);
    }

    /**
     * A bracket's value as the data path reads it (the text between {@code <} and {@code >}): {@link Item}, {@link Ore} or {@link Unknown}.
     * Shared with the KubeJS runtime so both paths resolve brackets alike.
     */
    public static Value bracketValue(String inner) {
        return bracket(inner == null ? "" : inner.strip());
    }

    /** {@code mod:name}, {@code mod:name:meta}, {@code mod:name:*}, {@code ore:name}; other bracket kinds are unknown. */
    private static Value bracket(String inner) {
        if (inner.startsWith("ore:")) return new Ore(inner.substring(4), 1);
        if (inner.startsWith("item:")) inner = inner.substring(5);
        if (inner.startsWith("liquid:") || inner.startsWith("fluid:") || inner.startsWith("entity:") || inner.startsWith("potion:")
                || inner.startsWith("enchantment:") || inner.startsWith("blockstate:")) return new Unknown("<" + inner + ">");
        return item(inner, -2);
    }

    /** {@code meta}: -2 = read it from the name ({@code mod:name:3}), -1 = any. */
    private static Value item(String name, int meta) {
        String[] p = name.split(":");
        if (p.length < 2) return new Item("minecraft:" + name, meta == -2 ? 0 : meta, 1);
        if (p.length >= 3 && meta == -2) {
            int m = p[2].equals("*") ? -1 : parseInt(p[2], 0);
            return new Item(p[0] + ":" + p[1], m, 1);
        }
        return new Item(p[0] + ":" + p[1], meta == -2 ? 0 : meta, 1);
    }

    private static int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.strip());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Value listOrMap() {
        pos++; // [
        List<Value> items = new ArrayList<>();
        Map<String, Value> map = null;
        while (true) {
            skipSpace();
            if (pos >= src.length()) break;
            if (peek(']')) {
                pos++;
                break;
            }
            if (peek(':')) { // Groovy empty map [:]
                pos++;
                map = new LinkedHashMap<>();
                continue;
            }
            int mark = pos;
            String key = null;
            if (peek('"') || peek('\'')) key = string();
            else key = identifier();
            skipSpace();
            if (key != null && peek(':')) {
                pos++;
                if (map == null) map = new LinkedHashMap<>();
                map.put(key, expression());
            } else {
                pos = mark;
                items.add(expression());
            }
            skipSpace();
            if (peek(',')) pos++;
        }
        return map != null ? new MapV(map) : new ListV(items);
    }

    private List<Value> arguments(char open, char close) {
        List<Value> args = new ArrayList<>();
        pos++; // open
        while (true) {
            skipSpace();
            if (pos >= src.length()) break;
            if (peek(close)) {
                pos++;
                break;
            }
            // Groovy named argument (key: value) becomes a one-entry map
            int mark = pos;
            String key = identifier();
            skipSpace();
            if (key != null && peek(':') && !src.startsWith("::", pos)) {
                pos++;
                args.add(new MapV(Map.of(key, expression())));
            } else {
                pos = mark;
                args.add(expression());
            }
            skipSpace();
            if (peek(',')) pos++;
        }
        // a Groovy closure after the arguments is not recipe data
        skipSpace();
        if (peek('{')) skipBlock();
        return args;
    }

    private void skipBlock() {
        int depth = 0;
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '{') depth++;
            if (c == '}' && --depth == 0) return;
        }
    }

    private String string() {
        char q = src.charAt(pos++);
        StringBuilder sb = new StringBuilder();
        while (pos < src.length() && src.charAt(pos) != q) {
            char c = src.charAt(pos++);
            if (c == '\\' && pos < src.length()) c = src.charAt(pos++);
            sb.append(c);
        }
        pos++;
        return sb.toString();
    }

    private Value number() {
        int start = pos;
        if (src.charAt(pos) == '-') pos++;
        while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) pos++;
        while (pos < src.length() && "fFdDlL".indexOf(src.charAt(pos)) >= 0) pos++;
        try {
            return new Num(Double.parseDouble(src.substring(start, pos).replaceAll("[fFdDlL]$", "")));
        } catch (NumberFormatException e) {
            return new Num(0);
        }
    }

    private String identifier() {
        skipSpace();
        int start = pos;
        while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_' || src.charAt(pos) == '$')) pos++;
        return pos == start ? null : src.substring(start, pos);
    }

    private boolean peek(char c) {
        return pos < src.length() && src.charAt(pos) == c;
    }

    private void skipSpace() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }
}

package legacyconnector.v1_7_10.net.minecraft.nbt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Parses the textual NBT of commands, item definitions and mod data files with the 1.7.10 grammar, which is looser than the modern
 * {@code TagParser} (and 1.12's): a name runs to the pair's first {@code :} and an unquoted value runs to the next {@code ,} outside
 * brackets, so {@code {AmmoType:mod:bullet}} is the string {@code "mod:bullet"}; a value is typed by its suffix ({@code 1b}, {@code 2s},
 * {@code 3L}, {@code 1.5f}, {@code 2d}, a bare decimal is a double), {@code true}/{@code false} are bytes, {@code [1,2]} is an int array,
 * and whatever does not parse as a number stays a string. Mods' data written for 1.7.10 (HeroPack equipment, recipes in config files)
 * relies on these rules.
 */
public class JsonToNBT {
    private static final String INT_ARRAY = "\\[[-\\d|,\\s]+\\]";

    public static NBTBase func_150315_a(String text) throws NBTException {
        text = text.trim();
        if (topLevelCount(text) != 1) throw new NBTException("Encountered multiple top tags, only one expected");
        Node root = text.startsWith("{") ? node("tag", text) : node(nameOf(text, false), valueOf(text, false));
        return root.build();
    }

    /** Opening brackets at depth 0 (a text without brackets counts as one tag); checks quotes and bracket balance on the way. */
    private static int topLevelCount(String text) throws NBTException {
        int count = 0;
        boolean quoted = false;
        Deque<Character> open = new ArrayDeque<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                if (i > 0 && text.charAt(i - 1) == '\\') {
                    if (!quoted) throw new NBTException("Illegal use of \\\": " + text);
                } else {
                    quoted = !quoted;
                }
            } else if (!quoted) {
                if (c == '{' || c == '[') {
                    if (open.isEmpty()) count++;
                    open.push(c);
                } else {
                    closeBracket(open, c, text);
                }
            }
        }
        if (quoted) throw new NBTException("Unbalanced quotation: " + text);
        if (!open.isEmpty()) throw new NBTException("Unbalanced brackets: " + text);
        return count == 0 && !text.isEmpty() ? 1 : count;
    }

    private static void closeBracket(Deque<Character> open, char c, String text) throws NBTException {
        if (c == '}' && (open.isEmpty() || open.pop() != '{')) throw new NBTException("Unbalanced curly brackets {}: " + text);
        if (c == ']' && (open.isEmpty() || open.pop() != '[')) throw new NBTException("Unbalanced square brackets []: " + text);
    }

    private static Node node(String name, String value) throws NBTException {
        value = value.trim();
        topLevelCount(value);
        boolean compound = value.startsWith("{");
        if (!compound && !(value.startsWith("[") && !value.matches(INT_ARRAY))) return new Node(name, value);
        if (!value.endsWith(compound ? "}" : "]")) throw new NBTException("Unable to locate ending bracket for: " + value);
        Node node = new Node(name, compound);
        String rest = value.substring(1, value.length() - 1);
        while (!rest.isEmpty()) {
            String pair = nextPair(rest, !compound);
            // a list element that is empty (",," or a leading ",") has nothing to add; 1.7.10 looped on it forever
            if (pair.isEmpty()) break;
            node.children.add(node(nameOf(pair, !compound), valueOf(pair, !compound)));
            if (rest.length() < pair.length() + 1) break;
            char next = rest.charAt(pair.length());
            if (next != ',' && next != '{' && next != '}' && next != '[' && next != ']') {
                throw new NBTException("Unexpected token '" + next + "' at: " + rest.substring(pair.length()));
            }
            rest = rest.substring(pair.length() + 1);
        }
        return node;
    }

    /** The first "name:value" pair (a bare value in a list) of {@code text}: up to the next comma outside brackets and quotes. */
    private static String nextPair(String text, boolean inList) throws NBTException {
        int colon = indexOutsideQuotes(text, ':');
        if (colon < 0 && !inList) throw new NBTException("Unable to locate name/value separator for string: " + text);
        int comma = indexOutsideQuotes(text, ',');
        if (comma >= 0 && comma < colon && !inList) throw new NBTException("Name error at: " + text);
        if (inList && (colon < 0 || colon > comma)) colon = -1;
        Deque<Character> open = new ArrayDeque<>();
        boolean quoted = false;
        boolean valueIsQuoted = false;
        boolean seenText = false;
        int quoteEnd = 0;
        int i = colon + 1;
        for (; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                if (i > 0 && text.charAt(i - 1) == '\\') {
                    if (!quoted) throw new NBTException("Illegal use of \\\": " + text);
                } else {
                    quoted = !quoted;
                    if (quoted && !seenText) valueIsQuoted = true;
                    if (!quoted) quoteEnd = i;
                }
            } else if (!quoted) {
                if (c == '{' || c == '[') {
                    open.push(c);
                } else {
                    closeBracket(open, c, text);
                    if (c == ',' && open.isEmpty()) return text.substring(0, i);
                }
            }
            if (!Character.isWhitespace(c)) {
                // a quoted value ends at its closing quote
                if (!quoted && valueIsQuoted && quoteEnd != i) return text.substring(0, quoteEnd + 1);
                seenText = true;
            }
        }
        return text.substring(0, i);
    }

    private static String nameOf(String pair, boolean inList) throws NBTException {
        if (inList) {
            pair = pair.trim();
            if (pair.startsWith("{") || pair.startsWith("[")) return "";
        }
        int colon = pair.indexOf(':');
        if (colon >= 0) return pair.substring(0, colon).trim();
        if (inList) return "";
        throw new NBTException("Unable to locate name/value separator for string: " + pair);
    }

    private static String valueOf(String pair, boolean inList) throws NBTException {
        if (inList) {
            pair = pair.trim();
            if (pair.startsWith("{") || pair.startsWith("[")) return pair;
        }
        int colon = pair.indexOf(':');
        if (colon >= 0) return pair.substring(colon + 1).trim();
        if (inList) return pair;
        throw new NBTException("Unable to locate name/value separator for string: " + pair);
    }

    /** Index of {@code target} outside quotes, or -1 when a bracket opens first. */
    private static int indexOutsideQuotes(String text, char target) {
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                if (i == 0 || text.charAt(i - 1) != '\\') quoted = !quoted;
            } else if (!quoted) {
                if (c == target) return i;
                if (c == '{' || c == '[') return -1;
            }
        }
        return -1;
    }

    /** A parsed name with a compound, a list or a primitive value. */
    private static final class Node {
        final String name;
        final String value;
        final Boolean compound;
        final List<Node> children = new ArrayList<>();

        Node(String name, String value) {
            this.name = name;
            this.value = value;
            this.compound = null;
        }

        Node(String name, boolean compound) {
            this.name = name;
            this.value = null;
            this.compound = compound;
        }

        NBTBase build() {
            if (compound == null) return primitive(value);
            if (compound) {
                NBTTagCompound tag = new NBTTagCompound();
                for (Node child : children) tag.setTag(child.name, child.build());
                return tag;
            }
            NBTTagList list = new NBTTagList();
            for (Node child : children) list.appendTag(child.build());
            return list;
        }
    }

    private static NBTBase primitive(String v) {
        try {
            if (v.matches("[-+]?[0-9]*\\.?[0-9]+[d|D]")) return new NBTTagDouble(Double.parseDouble(v.substring(0, v.length() - 1)));
            if (v.matches("[-+]?[0-9]*\\.?[0-9]+[f|F]")) return new NBTTagFloat(Float.parseFloat(v.substring(0, v.length() - 1)));
            if (v.matches("[-+]?[0-9]+[b|B]")) return new NBTTagByte(Byte.parseByte(v.substring(0, v.length() - 1)));
            if (v.matches("[-+]?[0-9]+[l|L]")) return new NBTTagLong(Long.parseLong(v.substring(0, v.length() - 1)));
            if (v.matches("[-+]?[0-9]+[s|S]")) return new NBTTagShort(Short.parseShort(v.substring(0, v.length() - 1)));
            if (v.matches("[-+]?[0-9]+")) return new NBTTagInt(Integer.parseInt(v));
            if (v.matches("[-+]?[0-9]*\\.?[0-9]+")) return new NBTTagDouble(Double.parseDouble(v));
            if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) return new NBTTagByte((byte) (Boolean.parseBoolean(v) ? 1 : 0));
            if (v.startsWith("[") && v.endsWith("]")) {
                if (v.length() <= 2) return new NBTTagIntArray(new int[0]);
                String inner = v.substring(1, v.length() - 1);
                String[] parts = inner.split(",");
                try {
                    int[] ints = new int[Math.max(1, parts.length)];
                    if (parts.length <= 1) ints[0] = Integer.parseInt(inner.trim());
                    else for (int i = 0; i < parts.length; i++) ints[i] = Integer.parseInt(parts[i].trim());
                    return new NBTTagIntArray(ints);
                } catch (NumberFormatException e) {
                    return new NBTTagString(v);
                }
            }
            if (v.startsWith("\"") && v.endsWith("\"") && v.length() > 2) v = v.substring(1, v.length() - 1);
            return new NBTTagString(v.replace("\\\"", "\""));
        } catch (NumberFormatException e) {
            return new NBTTagString(v.replace("\\\"", "\""));
        }
    }
}

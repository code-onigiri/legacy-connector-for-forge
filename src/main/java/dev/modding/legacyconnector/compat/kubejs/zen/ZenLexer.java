package dev.modding.legacyconnector.compat.kubejs.zen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * On-demand ZenScript tokenizer. The parser can move it to any offset ({@link #reset}), which is how bracket handlers
 * ({@code <minecraft:wool:3>}) are read as raw text only where an expression starts. {@code #} starts a line comment;
 * when it is the first thing on its line and names a preprocessor, the line is also recorded as one.
 */
final class ZenLexer {

    /** NUMBER: an integer literal; FLOAT: a literal with a decimal point, an exponent or an f/d suffix. */
    enum Kind { IDENT, KEYWORD, NUMBER, FLOAT, STRING, OP, EOF, ERROR }

    record Token(Kind kind, String text, int start, int end, int line) {
        boolean is(String s) {
            return (kind == Kind.OP || kind == Kind.KEYWORD) && text.equals(s);
        }

        /** An identifier or a keyword: what may follow a dot or name a map key. */
        boolean isWord() {
            return kind == Kind.IDENT || kind == Kind.KEYWORD;
        }
    }

    static final Set<String> KEYWORDS = Set.of("function", "in", "has", "as", "to", "if", "else", "for", "while", "return",
            "var", "val", "global", "static", "instanceof", "break", "continue", "null", "true", "false", "import", "zenClass",
            "zenConstructor", "frigginClass", "frigginConstructor", "this");

    /** Preprocessor names CraftTweaker 4 and its add-ons know; any other {@code #word} line is a comment. */
    static final Set<String> PREPROCESSORS = Set.of("priority", "loader", "modloaded", "norun", "ignoreBracketErrors", "debug",
            "profile", "sideonly", "disable_search_tree", "reloadable", "notreloadable", "hardfail", "nowarn", "onlyIf",
            "suppressErrors", "zslint");

    private static final String[] OPS2 = {"..", "&&", "||", "==", "!=", "<=", ">=", "+=", "-=", "*=", "/=", "%=", "~=", "|=", "&=",
            "^="};
    private static final String OPS1 = "{}[]().,;:?+-*/%~|&^!<>=$@";

    private final String src;
    private final int[] lineStarts;
    private int pos;
    private final Map<Integer, ZenAst.Preprocessor> preprocessors = new LinkedHashMap<>();

    ZenLexer(String src) {
        this.src = src;
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < src.length(); i++) {
            if (src.charAt(i) == '\n') {
                starts.add(i + 1);
            }
        }
        lineStarts = starts.stream().mapToInt(Integer::intValue).toArray();
    }

    String source() {
        return src;
    }

    int lineOf(int offset) {
        int i = Arrays.binarySearch(lineStarts, offset);
        return (i >= 0 ? i : -i - 2) + 1;
    }

    void reset(int offset) {
        pos = offset;
    }

    List<ZenAst.Preprocessor> preprocessors() {
        return new ArrayList<>(preprocessors.values());
    }

    /** Reads everything up to the next newline-free {@code >} starting at {@code from} (just after the {@code <}). */
    String[] scanBracket(int from) {
        int i = from;
        while (i < src.length()) {
            char c = src.charAt(i);
            if (c == '>') {
                StringBuilder raw = new StringBuilder();
                for (int k = from; k < i; k++) {
                    if (!Character.isWhitespace(src.charAt(k))) {
                        raw.append(src.charAt(k));
                    }
                }
                return new String[]{raw.toString(), Integer.toString(i + 1)};
            }
            if (c == '\n' || c == ';' || c == '<') {
                return null;
            }
            i++;
        }
        return null;
    }

    Token next() {
        skipTrivia();
        if (pos >= src.length()) {
            return new Token(Kind.EOF, "<end of file>", pos, pos, lineOf(pos));
        }
        int start = pos;
        int line = lineOf(start);
        char c = src.charAt(pos);
        if (Character.isLetter(c) || c == '_') {
            while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
                pos++;
            }
            String word = src.substring(start, pos);
            return new Token(KEYWORDS.contains(word) ? Kind.KEYWORD : Kind.IDENT, word, start, pos, line);
        }
        if (c >= '0' && c <= '9') {
            return number(start, line);
        }
        if (c == '"' || c == '\'') {
            return string(start, line, c);
        }
        for (String op : OPS2) {
            if (src.startsWith(op, pos)) {
                pos += op.length();
                return new Token(Kind.OP, op, start, pos, line);
            }
        }
        if (OPS1.indexOf(c) >= 0) {
            pos++;
            return new Token(Kind.OP, String.valueOf(c), start, pos, line);
        }
        pos++;
        return new Token(Kind.ERROR, "unexpected character '" + c + "'", start, pos, line);
    }

    private void skipTrivia() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isWhitespace(c)) {
                pos++;
            } else if (c == '#') {
                int end = lineEnd(pos);
                if (firstOnLine(pos)) {
                    preprocessor(pos, end);
                }
                pos = end;
            } else if (src.startsWith("//", pos)) {
                pos = lineEnd(pos);
            } else if (src.startsWith("/*", pos)) {
                int end = src.indexOf("*/", pos + 2);
                pos = end < 0 ? src.length() : end + 2;
            } else {
                return;
            }
        }
    }

    private int lineEnd(int from) {
        int end = src.indexOf('\n', from);
        return end < 0 ? src.length() : end;
    }

    private boolean firstOnLine(int at) {
        for (int i = at - 1; i >= 0; i--) {
            char c = src.charAt(i);
            if (c == '\n') {
                return true;
            }
            if (!Character.isWhitespace(c)) {
                return false;
            }
        }
        return true;
    }

    private void preprocessor(int start, int end) {
        String[] words = src.substring(start + 1, end).trim().split("\\s+");
        if (words.length == 0 || !PREPROCESSORS.contains(words[0])) {
            return; // an ordinary '#' comment
        }
        preprocessors.putIfAbsent(start, new ZenAst.Preprocessor(lineOf(start), words[0],
                List.of(Arrays.copyOfRange(words, 1, words.length))));
    }

    private Token number(int start, int line) {
        if (src.startsWith("0x", pos) || src.startsWith("0X", pos)) {
            pos += 2;
            int digits = pos;
            while (pos < src.length() && Character.digit(src.charAt(pos), 16) >= 0) {
                pos++;
            }
            String hex = src.substring(digits, pos);
            if (pos < src.length() && (src.charAt(pos) == 'l' || src.charAt(pos) == 'L')) {
                pos++;
            }
            if (hex.isEmpty()) {
                return new Token(Kind.ERROR, "malformed hex number", start, pos, line);
            }
            return new Token(Kind.NUMBER, "0x" + hex, start, pos, line);
        }
        while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
            pos++;
        }
        String intPart = src.substring(start, pos);
        String frac = "";
        if (pos + 1 < src.length() && src.charAt(pos) == '.' && Character.isDigit(src.charAt(pos + 1))) {
            int f = pos;
            pos++;
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            frac = src.substring(f, pos);
        }
        String exp = "";
        if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
            int e = pos + 1;
            if (e < src.length() && (src.charAt(e) == '+' || src.charAt(e) == '-')) {
                e++;
            }
            if (e < src.length() && Character.isDigit(src.charAt(e))) {
                int s = pos;
                pos = e;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
                exp = src.substring(s, pos);
            }
        }
        boolean isFloat = !frac.isEmpty() || !exp.isEmpty();
        if (pos < src.length() && "fFdDlL".indexOf(src.charAt(pos)) >= 0) {
            isFloat |= "fFdD".indexOf(src.charAt(pos)) >= 0;
            pos++;
        }
        // ZenScript reads 007 as 7; JavaScript would read it as octal (or reject it).
        String normalized = intPart.replaceFirst("^0+(?=\\d)", "");
        return new Token(isFloat ? Kind.FLOAT : Kind.NUMBER, normalized + frac + exp, start, pos, line);
    }

    private Token string(int start, int line, char quote) {
        pos++;
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == quote) {
                pos++;
                return new Token(Kind.STRING, sb.toString(), start, pos, line);
            }
            if (c == '\n') {
                break;
            }
            if (c == '\\' && pos + 1 < src.length()) {
                char e = src.charAt(pos + 1);
                pos += 2;
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case '0' -> sb.append('\0');
                    case 'u' -> {
                        if (pos + 4 <= src.length()) {
                            try {
                                sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                                pos += 4;
                            } catch (NumberFormatException ex) {
                                sb.append('u');
                            }
                        } else {
                            sb.append('u');
                        }
                    }
                    default -> sb.append(e); // \" \' \\ and unknown escapes keep the character
                }
                continue;
            }
            sb.append(c);
            pos++;
        }
        return new Token(Kind.ERROR, "unterminated string", start, pos, line);
    }
}

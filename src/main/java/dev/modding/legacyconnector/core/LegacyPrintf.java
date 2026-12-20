package dev.modding.legacyconnector.core;

import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Legacy translations are {@code String.format} patterns ({@code "%d blocks"}, {@code "%.2f %.2f %.2f"}, {@code "%2$.1f%%"}); 1.13+
 * translations only know {@code %s} and {@code %n$s} and show any other pattern raw. {@link #rewrite} turns such a template into one the
 * modern formatter accepts: each other conversion is formatted from its argument into literal text, each {@code %s} gets its explicit
 * position so the arguments keep their numbers. Numbers are coerced to the conversion as 1.7.10's users expected ({@code %d} of a double
 * is rounded, {@code %f} of an int is widened): 1.7.10 printed "Format error" for those, which was never the intent.
 */
public final class LegacyPrintf {
    private static final Pattern SPEC = Pattern.compile("%(\\d+\\$)?([-#+ 0,(<]*)(\\d+)?(\\.\\d+)?([a-zA-Z%])");

    private LegacyPrintf() {}

    /** The template unchanged when the modern formatter already accepts it, else the rewritten one; null args read as none. */
    public static String rewrite(String template, Object[] args) {
        if (template == null || template.indexOf('%') < 0 || modernOnly(template)) return template;
        Matcher m = SPEC.matcher(template);
        StringBuilder out = new StringBuilder(template.length() + 16);
        int last = 0, next = 0;
        while (m.find()) {
            out.append(template, last, m.start());
            last = m.end();
            char conv = m.group(5).charAt(0);
            if (conv == '%') { out.append("%%"); continue; }
            if (conv == 'n') { out.append('\n'); continue; }
            int index = m.group(1) != null ? Integer.parseInt(m.group(1).substring(0, m.group(1).length() - 1)) - 1 : next++;
            boolean plain = (conv == 's' || conv == 'S') && m.group(2).isEmpty() && m.group(3) == null && m.group(4) == null;
            if (plain) {
                out.append('%').append(index + 1).append("$s");
                continue;
            }
            Object arg = args != null && index >= 0 && index < args.length ? args[index] : null;
            out.append(format(m.group(), arg).replace("%", "%%"));
        }
        out.append(template, last, template.length());
        return out.toString();
    }

    /** {@code String.format} that coerces numbers to the conversion and falls back to the raw spec. */
    public static String format(String pattern, Object... args) {
        if (pattern == null) return null;
        try {
            return String.format(Locale.ROOT, pattern, args);
        } catch (IllegalFormatException e) {
            // fall through to the per-spec coercion
        }
        Matcher m = SPEC.matcher(pattern);
        StringBuilder out = new StringBuilder();
        int last = 0, next = 0;
        while (m.find()) {
            out.append(pattern, last, m.start());
            last = m.end();
            char conv = m.group(5).charAt(0);
            if (conv == '%') { out.append('%'); continue; }
            if (conv == 'n') { out.append('\n'); continue; }
            int index = m.group(1) != null ? Integer.parseInt(m.group(1).substring(0, m.group(1).length() - 1)) - 1 : next++;
            Object arg = args != null && index >= 0 && index < args.length ? args[index] : null;
            out.append(format(m.group(), arg));
        }
        out.append(pattern, last, pattern.length());
        return out.toString();
    }

    private static String format(String spec, Object arg) {
        String single = spec.replaceFirst("^%\\d+\\$", "%");
        char conv = single.charAt(single.length() - 1);
        Object value = arg instanceof net.minecraft.network.chat.Component c ? c.getString() : arg;
        if (value instanceof Number n) {
            if ("doxX".indexOf(conv) >= 0 && (n instanceof Double || n instanceof Float)) value = Math.round(n.doubleValue());
            else if ("eEfgGaA".indexOf(conv) >= 0 && !(n instanceof Double || n instanceof Float)) value = n.doubleValue();
        } else if (value instanceof String s && "doxXeEfgGaA".indexOf(conv) >= 0) {
            try {
                value = "doxX".indexOf(conv) >= 0 ? (Object) Long.parseLong(s.trim()) : (Object) Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                return s;
            }
        }
        try {
            return String.format(Locale.ROOT, single, value);
        } catch (IllegalFormatException e) {
            return String.valueOf(value);
        }
    }

    /** True when every {@code %} starts {@code %%}, {@code %s} or {@code %n$s}: what TranslatableContents parses. */
    private static boolean modernOnly(String t) {
        for (int i = t.indexOf('%'); i >= 0; i = t.indexOf('%', i + 1)) {
            int j = i + 1;
            if (j >= t.length()) return false;
            char c = t.charAt(j);
            if (c == '%') { i = j; continue; }
            if (c == 's') continue;
            while (j < t.length() && Character.isDigit(t.charAt(j))) j++;
            if (j + 1 < t.length() && j > i + 1 && t.charAt(j) == '$' && t.charAt(j + 1) == 's') continue;
            return false;
        }
        return true;
    }
}

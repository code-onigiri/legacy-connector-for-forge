package dev.modding.legacyconnector.core;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Legacy tooltip text with colours a mod's own {@code FontRenderer} decodes. A 1.12 mod that wants more than the 16 section-sign colours
 * supplies a font renderer ({@code Item.getFontRenderer}) and writes a colour as three characters U+E700 + red, U+E700 + green, U+E700 + blue
 * (a marker byte in the private-use block, then one character per channel); its renderer turns the three characters into a colour and draws nothing
 * for them. The modern font knows no such renderer and draws three boxes, so the characters are decoded where legacy text becomes a component:
 * each triple sets the colour of the text after it, section-sign codes work as in {@code Stacks1122.legacyText}.
 */
public final class PrivateUseColors {
    /** The block the channel characters live in: 0xE700..0xE7FF. */
    private static final int BASE = 0xE700;

    private PrivateUseColors() {}

    /** A channel character: 1.12's glyph widths were 0 for the whole block. */
    public static boolean channel(char c) {
        return (c & 0xFF00) == BASE;
    }

    /** True when the text has a colour triple (three channel characters in a row). */
    public static boolean has(String text) {
        for (int i = 0; i + 2 < text.length(); i++) {
            if (channel(text.charAt(i)) && channel(text.charAt(i + 1)) && channel(text.charAt(i + 2))) return true;
        }
        return false;
    }

    /** True when the text has any channel character, also one of a triple that was taken apart (text measured one character at a time). */
    public static boolean any(String text) {
        for (int i = 0; i < text.length(); i++) if (channel(text.charAt(i))) return true;
        return false;
    }

    /** The text without its channel characters, which have no width. */
    public static String strip(String text) {
        if (!any(text)) return text;
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) if (!channel(text.charAt(i))) out.append(text.charAt(i));
        return out.toString();
    }

    /** The text as styled components: colour triples and section-sign codes decoded; a lone channel character is dropped. */
    public static Component decode(String text) {
        MutableComponent root = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (channel(c)) {
                if (i + 2 < text.length() && channel(text.charAt(i + 1)) && channel(text.charAt(i + 2))) {
                    flush(root, run, style);
                    int rgb = ((c & 0xFF) << 16) | ((text.charAt(i + 1) & 0xFF) << 8) | (text.charAt(i + 2) & 0xFF);
                    style = style.withColor(TextColor.fromRgb(rgb));
                    i += 2;
                }
                continue;
            }
            if (c == '§' && i + 1 < text.length()) {
                ChatFormatting f = ChatFormatting.getByCode(Character.toLowerCase(text.charAt(++i)));
                if (f == null) continue;
                flush(root, run, style);
                style = f == ChatFormatting.RESET ? Style.EMPTY : f.isColor() ? Style.EMPTY.applyFormat(f) : style.applyFormat(f);
            } else {
                run.append(c);
            }
        }
        flush(root, run, style);
        return root;
    }

    private static void flush(MutableComponent root, StringBuilder run, Style style) {
        if (run.length() == 0) return;
        root.append(Component.literal(run.toString()).withStyle(style));
        run.setLength(0);
    }
}

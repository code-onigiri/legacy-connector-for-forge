package dev.modding.legacyconnector.v1_7_10.bridge;

import net.minecraft.network.chat.Component;

/**
 * Legacy strings on their way to modern text (item names, tooltips, hovering text, the game font's view).
 *
 * <p>DragonAPI replaces {@code mc.fontRenderer} with its {@code DelegateFontRenderer}: every custom font a mod registers
 * through {@code addRenderer} (ChromatiCraft's GUI, lexicon, HUD and obfuscated rune fonts, ...) gets a two-character key,
 * U+FFFC followed by the char {@code 0x200 + n}, and a string containing a key is drawn with that font, the key removed
 * ({@code DelegateFontRenderer.getRenderer}/{@code stripFlags}). ChromatiCraft prefixes the names of crystal items of
 * colours the player has not discovered with the obfuscated font's key. Modern text is drawn by the modern font, which
 * knows none of these fonts and would draw the key as a box and a stray letter ("ȃ"); the key is dropped instead, as
 * DragonAPI's {@code stripFlags} does. Legacy code keeps the keyed strings, so its own {@code drawString} calls on
 * {@code mc.fontRenderer} still reach the mod's font.
 */
public final class LegacyText {
    /** DragonAPI's font key marker ({@code DelegateFontRenderer.keyChar}). */
    public static final char FONT_KEY = '￼';

    private LegacyText() {
    }

    /**
     * The text without DragonAPI font keys and control characters other than the line break; the same string (no copy) when it has
     * none. 1.7.10's font drew a char below U+0020 as nothing, with no width (its {@code glyph_sizes} entries are empty), so text a mod
     * read from its own files showed none of them: Enchiridion's book pages mark headings with SOH/STX and end lines with CR. The modern
     * font draws a box for each. Line breaks stay: wrapping splits at them ({@link #stripLine} drops them too, for one drawn line).
     */
    public static String strip(String text) {
        if (text == null) return null;
        text = dropControls(text, false);
        int i = text.indexOf(FONT_KEY);
        if (i < 0) return text;
        StringBuilder out = new StringBuilder(text.length());
        int from = 0;
        while (i >= 0) {
            out.append(text, from, i);
            // the key is the marker and the char after it; a marker at the very end is dropped alone
            from = Math.min(i + 2, text.length());
            i = text.indexOf(FONT_KEY, from);
        }
        out.append(text, from, text.length());
        return out.toString();
    }

    /** {@link #strip} for one drawn or measured line: line breaks, which 1.7.10 drew as nothing too, go as well. */
    public static String stripLine(String text) {
        return text == null ? null : strip(dropControls(text, true));
    }

    /** True for the chars 1.7.10's font gave no glyph and no width: C0 controls, the line break only when {@code lineBreak}. */
    public static boolean isControl(char c, boolean lineBreak) {
        return c < 0x20 && (lineBreak || c != '\n');
    }

    private static String dropControls(String text, boolean lineBreak) {
        int n = text.length(), i = 0;
        while (i < n && !isControl(text.charAt(i), lineBreak)) i++;
        if (i == n) return text;
        StringBuilder out = new StringBuilder(n);
        out.append(text, 0, i);
        for (; i < n; i++) {
            char c = text.charAt(i);
            if (!isControl(c, lineBreak)) out.append(c);
        }
        return out.toString();
    }

    /** Insertion prefix tagging a component made from text that holds a font key (see {@link #literal}). */
    private static final String FONT_KEY_TAG = "\u0000legacyconnector:fontkey\u0000";

    /**
     * A literal component of legacy text (font keys dropped; section-sign codes are kept and styled by the modern font). Text holding a
     * font key is tagged with the original text (the style's insertion), so a tooltip can draw it with the legacy font renderer that
     * knows the key's font ({@code LegacyFontLines}).
     */
    public static Component literal(String text) {
        var out = Component.literal(strip(text));
        if (text == null || text.indexOf(FONT_KEY) < 0) return out;
        return out.withStyle(s -> s.withInsertion(FONT_KEY_TAG + text));
    }

    /** The original legacy text a {@link #literal} component holding a font key was made from, or null. */
    public static String fontKeyText(net.minecraft.network.chat.Style style) {
        String insertion = style == null ? null : style.getInsertion();
        return insertion != null && insertion.startsWith(FONT_KEY_TAG) ? insertion.substring(FONT_KEY_TAG.length()) : null;
    }
}

package dev.modding.legacyconnector.core;

import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** Text of the versions that kept a stack's name and lore as plain strings with section-sign codes (up to 1.12.2). */
public final class LegacyText {
    private static final ChatFormatting[] FORMATS = {ChatFormatting.OBFUSCATED, ChatFormatting.BOLD, ChatFormatting.STRIKETHROUGH,
            ChatFormatting.UNDERLINE, ChatFormatting.ITALIC};

    private LegacyText() {}

    /** The text as the old string: styles become section-sign codes, a colour the nearest of the 16. Unstyled text comes back as it is, codes included. */
    public static String of(Component text) {
        StringBuilder out = new StringBuilder();
        Style[] active = {Style.EMPTY};
        text.visit((style, run) -> {
            if (!run.isEmpty()) {
                change(active[0], style, out);
                active[0] = style;
                out.append(run);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return out.toString();
    }

    private static void change(Style from, Style to, StringBuilder out) {
        ChatFormatting was = colour(from.getColor()), now = colour(to.getColor());
        boolean restart = was != now;
        for (ChatFormatting f : FORMATS) restart |= has(from, f) && !has(to, f);
        if (restart) out.append(now == null ? ChatFormatting.RESET : now); // a colour code ends the formats before it
        for (ChatFormatting f : FORMATS) if (has(to, f) && (restart || !has(from, f))) out.append(f);
    }

    private static boolean has(Style style, ChatFormatting format) {
        return switch (format) {
            case OBFUSCATED -> style.isObfuscated();
            case BOLD -> style.isBold();
            case STRIKETHROUGH -> style.isStrikethrough();
            case UNDERLINE -> style.isUnderlined();
            default -> style.isItalic();
        };
    }

    private static ChatFormatting colour(TextColor colour) {
        if (colour == null) return null;
        ChatFormatting best = null;
        int distance = Integer.MAX_VALUE;
        for (ChatFormatting f : ChatFormatting.values()) {
            if (!f.isColor()) continue;
            int r = (f.getColor() >> 16 & 255) - (colour.getValue() >> 16 & 255), g = (f.getColor() >> 8 & 255) - (colour.getValue() >> 8 & 255),
                    b = (f.getColor() & 255) - (colour.getValue() & 255);
            int d = r * r + g * g + b * b;
            if (d < distance) {
                distance = d;
                best = f;
            }
        }
        return best;
    }
}

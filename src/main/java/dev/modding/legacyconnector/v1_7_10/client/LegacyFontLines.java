package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import dev.modding.legacyconnector.v1_7_10.bridge.LegacyText;

/**
 * Tooltip lines that only a legacy font can draw. A mod that replaced {@code mc.fontRenderer} with its own (DragonAPI's delegate, which
 * draws text holding a font key with the font registered for it: ChromatiCraft's rune fonts) had its tooltip lines drawn by that font in
 * 1.7.10 ({@code GuiScreen.drawHoveringText}). The modern font cannot draw such fonts. A tooltip line whose legacy text has a font key
 * ({@link LegacyText#literal} tags it with the original text) is drawn by the legacy {@code mc.fontRenderer} instead, with that text, as
 * 1.7.10 drew it. Without a replaced font renderer the line stays modern text (the key dropped).
 */
public final class LegacyFontLines {
    private LegacyFontLines() {}

    /** A tooltip line drawn by the legacy font renderer. */
    public record Line(String text) implements TooltipComponent {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> e.register(Line.class, ClientLine::new));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, LegacyFontLines::onGather);
    }

    private static legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer legacyFont() {
        try {
            var mc = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft();
            var font = mc == null ? null : mc.fontRenderer;
            return font == null || font == legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer.INSTANCE ? null : font;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static void onGather(RenderTooltipEvent.GatherComponents event) {
        var elements = event.getTooltipElements();
        if (legacyFont() == null) return;
        for (int i = 0; i < elements.size(); i++) {
            var left = elements.get(i).left();
            if (left.isEmpty()) continue;
            String original = original(left.get());
            if (original != null) elements.set(i, Either.right(new Line(original)));
        }
    }

    /** The legacy text a line was made from, when it holds a font key. */
    private static String original(FormattedText text) {
        Optional<String> found = text.visit((style, part) -> {
            String tagged = LegacyText.fontKeyText(style);
            return tagged == null ? Optional.empty() : Optional.of(tagged);
        }, Style.EMPTY);
        return found.orElse(null);
    }

    private static final class ClientLine implements ClientTooltipComponent {
        private final String text;

        ClientLine(Line line) {
            this.text = line.text();
        }

        @Override
        public int getHeight() {
            return 10;
        }

        @Override
        public int getWidth(Font font) {
            var legacy = legacyFont();
            try {
                return legacy != null ? legacy.getStringWidth(text) : font.width(LegacyText.stripLine(text));
            } catch (RuntimeException | LinkageError e) {
                return font.width(LegacyText.stripLine(text));
            }
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            var legacy = legacyFont();
            if (legacy == null) {
                graphics.drawString(font, LegacyText.stripLine(text), x, y, -1, true);
                return;
            }
            RenderContext.beginGui(graphics);
            try {
                legacy.drawString(text, x, y, -1, true);
            } catch (RuntimeException | LinkageError e) {
                RenderContext.end();
                graphics.drawString(font, LegacyText.stripLine(text), x, y, -1, true);
                return;
            }
            RenderContext.end();
        }
    }
}

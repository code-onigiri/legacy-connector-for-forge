package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import dev.modding.legacyconnector.mixin.FontAccess;

/**
 * A modern font that draws and measures through a mod's 1.7.10 font renderer: the font Forge's {@code Item.getFontRenderer} gave a stack
 * for its tooltip and count. Styled text is handed over as the {@code §} codes 1.12 renderers read; line breaking stays the game's.
 */
public final class LegacyFont1710 extends Font {
    private static final Map<legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer, LegacyFont1710> FONTS = new WeakHashMap<>();
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Fonts");
    private static final java.util.Set<Class<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static boolean warned;

    private final legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer legacy;

    private LegacyFont1710(Font game, legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer legacy) {
        super(((FontAccess) game).legacyconnector$fonts(), false);
        this.legacy = legacy;
    }

    /** The font of a hosted 1.7.10 item's stack, or null when the item draws in the game's font. */
    public static Font forItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var legacy = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        var item = legacy == null ? null : legacy.getItem();
        if (item == null || !dev.modding.legacyconnector.v1_7_10.entity.LegacyHosts.overrides(item.getClass(), "getFontRenderer",
                legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class)) return null;
        try {
            return of(item.getFontRenderer(legacy));
        } catch (RuntimeException | LinkageError e) {
            if (FAILED.add(item.getClass())) LOG.warn("getFontRenderer of {} failed; its text is drawn in the game font", item.getClass().getName(), e);
            return null;
        }
    }

    /** The modern font for a legacy renderer; null for none or the game's own, which the game's font already is. */
    public static Font of(legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer renderer) {
        if (renderer == null || renderer == legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer.INSTANCE) return null;
        Font game = Minecraft.getInstance().font;
        if (game == null) return null;
        synchronized (FONTS) {
            return FONTS.computeIfAbsent(renderer, r -> new LegacyFont1710(game, r));
        }
    }

    /** The legacy renderer behind this font. */
    public legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer legacy() {
        return legacy;
    }

    @Override
    public int drawInBatch(String text, float x, float y, int color, boolean dropShadow, Matrix4f matrix, MultiBufferSource buffer, DisplayMode mode,
            int backgroundColor, int light, boolean bidirectional) {
        Integer end = draw(text, x, y, color, dropShadow, matrix, buffer, light);
        return end != null ? end : super.drawInBatch(text, x, y, color, dropShadow, matrix, buffer, mode, backgroundColor, light, bidirectional);
    }

    @Override
    public int drawInBatch(FormattedCharSequence text, float x, float y, int color, boolean dropShadow, Matrix4f matrix, MultiBufferSource buffer,
            DisplayMode mode, int backgroundColor, int light) {
        Integer end = draw(dev.modding.legacyconnector.v1_12_2.client.LegacyFont1122.legacyText(text), x, y, color, dropShadow, matrix, buffer, light);
        return end != null ? end : super.drawInBatch(text, x, y, color, dropShadow, matrix, buffer, mode, backgroundColor, light);
    }

    private Integer draw(String text, float x, float y, int color, boolean dropShadow, Matrix4f matrix, MultiBufferSource buffer, int light) {
        PoseStack pose = new PoseStack();
        pose.last().pose().set(matrix);
        RenderContext.beginWorld(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        try {
            return legacy.drawString(text, Math.round(x), Math.round(y), color, dropShadow);
        } catch (RuntimeException | LinkageError e) {
            warn(e);
            return null;
        } finally {
            RenderContext.end();
        }
    }

    @Override
    public int width(String text) {
        return measure(text);
    }

    @Override
    public int width(FormattedText text) {
        return measure(dev.modding.legacyconnector.v1_12_2.client.LegacyFont1122.legacyText(text));
    }

    @Override
    public int width(FormattedCharSequence text) {
        return measure(dev.modding.legacyconnector.v1_12_2.client.LegacyFont1122.legacyText(text));
    }

    private int measure(String text) {
        try {
            return legacy.getStringWidth(text);
        } catch (RuntimeException | LinkageError e) {
            warn(e);
            return super.width(text);
        }
    }

    private void warn(Throwable e) {
        if (warned) return;
        warned = true;
        LOG.warn("A legacy item font ({}) failed; drawing that text in the game font", legacy.getClass().getName(), e);
    }
}

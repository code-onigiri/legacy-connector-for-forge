package dev.modding.legacyconnector.v1_12_2.client;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * 1.12's {@code GameSettings.guiScale} as the plain field it was. Mods write it around their own computation and restore it (Botania's
 * {@code GuiLexicon.getMaxAllowedScale}: set 0, build a {@code ScaledResolution} for the largest scale, put the old value back), and the game
 * applied it only at the next window resize. The modern option resizes the window and rebuilds the open screen on every change, which re-entered
 * the legacy screen's {@code initGui} that made the write (StackOverflowError, #470). The write is deferred through {@link DeferredOption}.
 */
public final class LegacyGuiScale {
    private LegacyGuiScale() {}

    /** The value legacy code sees: its own last write until that is applied, else the game's option. */
    public static int read(IntSupplier modern) {
        return DeferredOption.GUI_SCALE.read(modern);
    }

    /** A legacy write: visible to legacy reads now, applied to the game's option by {@code defer} (only if it still differs then). */
    public static void write(int value, Consumer<Runnable> defer, IntSupplier modern, IntConsumer apply) {
        DeferredOption.GUI_SCALE.write(Math.max(0, value), defer, modern, apply);
    }

    /** {@link #write} deferred to the next task of the render thread (client only). */
    public static void writeDeferred(int value, IntSupplier modern, IntConsumer apply) {
        DeferredOption.GUI_SCALE.writeDeferred(Math.max(0, value), modern, apply);
    }

    /** Tests only. */
    static void reset() {
        DeferredOption.GUI_SCALE.reset();
    }
}

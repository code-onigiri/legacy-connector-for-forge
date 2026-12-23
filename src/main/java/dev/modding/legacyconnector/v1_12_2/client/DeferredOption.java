package dev.modding.legacyconnector.v1_12_2.client;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * A 1.12 {@code GameSettings} field that was plain data, hosted on a modern option whose change has a synchronous side effect (a window resize
 * and screen rebuild, a rebuild of every render section). Mods write such fields around their own computation or rendering and restore them, and
 * 1.12 applied the value only later (next resize, next renderer reload). A legacy write is kept here and read back by legacy code at once; the
 * modern option is changed once, on the next render-thread task, and only when the written value still differs from it then. Render thread only.
 */
public final class DeferredOption {
    /** {@code guiScale}: the modern option resizes the window and re-inits the open screen (#470). */
    public static final DeferredOption GUI_SCALE = new DeferredOption();
    /** {@code ambientOcclusion}: the modern option calls {@code LevelRenderer.allChanged()} (every render section is rebuilt). */
    public static final DeferredOption AMBIENT_OCCLUSION = new DeferredOption();

    private Integer pending;
    private boolean scheduled;

    DeferredOption() {}

    /** The value legacy code sees: its own last write until that is applied, else the game's option. */
    public int read(IntSupplier modern) {
        Integer p = pending;
        return p != null ? p : modern.getAsInt();
    }

    /** A legacy write: visible to legacy reads now, applied to the game's option by {@code defer} (only if it still differs then). */
    public void write(int value, Consumer<Runnable> defer, IntSupplier modern, IntConsumer apply) {
        pending = value;
        if (scheduled) return;
        scheduled = true;
        defer.accept(() -> flush(modern, apply));
    }

    /**
     * {@link #write} deferred to the next task of the render thread. Client only; the shim's GameSettings calls this rather than passing the
     * game's {@code Minecraft} itself (a shim class must verify on a dedicated server, ShimClientTypesTest).
     */
    public void writeDeferred(int value, IntSupplier modern, IntConsumer apply) {
        write(value, task -> net.minecraft.client.Minecraft.getInstance().tell(task), modern, apply);
    }

    void flush(IntSupplier modern, IntConsumer apply) {
        scheduled = false;
        Integer p = pending;
        pending = null;
        if (p != null && p != modern.getAsInt()) apply.accept(p);
    }

    /** Tests only. */
    void reset() {
        pending = null;
        scheduled = false;
    }
}

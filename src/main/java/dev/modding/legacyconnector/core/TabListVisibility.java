package dev.modding.legacyconnector.core;

/**
 * When the player list was last opened. Up to 1.20 {@code PlayerTabOverlay.visibilityId} held it ({@code Util.getMillis()} when {@code setVisible(true)}
 * found the list hidden); the tab hearts compared it with each entry's render visibility id to restart their health animation. 1.21.1 dropped the field
 * (per-player {@code HealthState}s are cleared instead), so the overlay records it again (mixin {@code PlayerTabOverlayVisibilityMixin}).
 */
public final class TabListVisibility {
    private TabListVisibility() {}

    /** Implemented by the client's {@code PlayerTabOverlay} (mixin). */
    public interface Holder {
        long legacyconnector$visibilityId();
    }

    /** The overlay's visibility id; 0 (the 1.19.2 field's initial value) for anything else. */
    public static long of(Object overlay) {
        return overlay instanceof Holder h ? h.legacyconnector$visibilityId() : 0L;
    }
}

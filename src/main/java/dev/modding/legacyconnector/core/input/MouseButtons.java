package dev.modding.legacyconnector.core.input;

/** Conversion between LWJGL 2 mouse binding codes and GLFW's button indexes. */
public final class MouseButtons {
    private static final int LAST_BUTTON = 7;
    private MouseButtons() {}

    public static boolean valid(int button) { return button >= 0 && button <= LAST_BUTTON; }

    /**
     * The display name of mouse button {@code button} (0 = left) as the controls screen shows it: the modern key's own name ("Left Button",
     * "Button 4", "Button 5", in the player's language). LWJGL 2 games formatted {@code key.mouseButton}, which 1.21 has no translation for, so
     * every extra button showed the same raw key and mods comparing names took mouse 4 and mouse 5 for one key.
     */
    public static String displayName(int button) {
        try {
            return com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(button).getDisplayName().getString();
        } catch (RuntimeException | LinkageError e) {
            return "Button " + (button + 1);
        }
    }

    /** A 1.12 key binding stores mouse button N as N - 100; -1 means no supported button. */
    public static int fromLegacyBinding(int code) {
        if (code < -100 || code > -100 + LAST_BUTTON) return -1;
        return code + 100;
    }
}

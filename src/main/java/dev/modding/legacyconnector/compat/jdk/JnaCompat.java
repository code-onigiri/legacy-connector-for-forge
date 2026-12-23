package dev.modding.legacyconnector.compat.jdk;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

/** JNA 3 signatures (Minecraft up to 1.12) on the JNA 5 the game ships; the loader's {@code JavaCompatRedirects} points the calls here. */
public final class JnaCompat {
    private JnaCompat() {}

    /** The hook's {@code lParam} was typed as a pointer; it is the same machine word. */
    public static WinDef.LRESULT CallNextHookEx(User32 user32, WinUser.HHOOK hook, int code, WinDef.WPARAM wParam, Pointer lParam) {
        return user32.CallNextHookEx(hook, code, wParam, new WinDef.LPARAM(Pointer.nativeValue(lParam)));
    }
}

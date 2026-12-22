package dev.modding.legacyconnector.v1_7_10.compat;

import dev.modding.legacyconnector.core.LegacyMods;
import java.lang.reflect.Constructor;
import legacyconnector.v1_7_10.net.minecraft.client.gui.GuiScreen;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.GuiScreenEvent;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;

/** Events normally injected around GuiScreen.handleInput by ModularUI 2's GuiScreenMixin. */
public enum ModularUiInput {
    MOUSE_PRE("MouseInputEvent$Pre"), MOUSE_POST("MouseInputEvent$Post"),
    KEY_PRE("KeyboardInputEvent$Pre"), KEY_POST("KeyboardInputEvent$Post");

    private final Constructor<? extends GuiScreenEvent> constructor;
    private static final java.lang.reflect.Method FRAME = frameHandler();
    private static final legacyconnector.v1_7_10.net.minecraft.util.Timer TIMER = new legacyconnector.v1_7_10.net.minecraft.util.Timer(60);

    private static java.lang.reflect.Method frameHandler() {
        if (MOUSE_PRE.constructor == null) return null;
        try {
            var loader = MOUSE_PRE.constructor.getDeclaringClass().getClassLoader();
            return Class.forName("com.cleanroommc.modularui.screen.ClientScreenHandler", false, loader).getMethod("onFrameUpdate");
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            return null;
        }
    }

    /** MinecraftMixin normally updates widget hit boxes at 60 Hz, independently of game ticks. */
    public static void frame() {
        if (FRAME == null) return;
        TIMER.updateTimer();
        try {
            for (int i = 0; i < TIMER.elapsedTicks; i++) FRAME.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ModularUI frame update failed", e);
        }
    }

    ModularUiInput(String type) {
        var mod = LegacyMods.byLegacyId("modularui2", "1.7.10");
        Constructor<? extends GuiScreenEvent> found = null;
        if (mod != null && mod.instance != null) {
            try {
                found = Class.forName("com.cleanroommc.modularui.api.event." + type, false, mod.instance.getClass().getClassLoader())
                        .asSubclass(GuiScreenEvent.class).getConstructor(GuiScreen.class);
            } catch (ClassNotFoundException | NoSuchMethodException ignored) {
                // Older releases do not supply these events.
            }
        }
        constructor = found;
    }

    public boolean post(GuiScreen screen) {
        if (constructor == null) return false;
        try {
            return MinecraftForge.EVENT_BUS.post(constructor.newInstance(screen));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create " + constructor, e);
        }
    }
}

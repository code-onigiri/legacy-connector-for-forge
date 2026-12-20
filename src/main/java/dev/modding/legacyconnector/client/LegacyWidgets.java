package dev.modding.legacyconnector.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

/**
 * Widgets that legacy mods add to the game's own screens (an InitGuiEvent button, such as an inventory tab beside the player inventory).
 * Recipe viewers (JEI, EMI) are told about them as exclusion areas, so their item panels do not draw over a tab that sticks out of a
 * screen's background, as NEI kept clear of 1.7.10's.
 */
public final class LegacyWidgets {
    private LegacyWidgets() {
    }

    /** A widget standing for a legacy mod's button. */
    public interface Added {
        /** Whether the legacy button is shown now. */
        boolean mcc$shown();
    }

    /** The areas (x, y, width, height) of the legacy widgets currently shown on a screen. */
    public static List<int[]> areas(Screen screen) {
        List<int[]> out = new ArrayList<>();
        if (screen == null) return out;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget w && child instanceof Added a && a.mcc$shown() && w.getWidth() > 0 && w.getHeight() > 0) {
                out.add(new int[] {w.getX(), w.getY(), w.getWidth(), w.getHeight()});
            }
        }
        return out;
    }
}

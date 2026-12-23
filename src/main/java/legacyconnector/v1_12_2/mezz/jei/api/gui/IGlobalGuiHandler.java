package legacyconnector.v1_12_2.mezz.jei.api.gui;

/** JEI 4 (1.12.2): areas JEI keeps clear of its overlay on every screen, and the ingredient a mod draws under the mouse on any screen. */
public interface IGlobalGuiHandler {
    default java.util.Collection<java.awt.Rectangle> getGuiExtraAreas() {
        return java.util.Collections.emptyList();
    }

    default Object getIngredientUnderMouse(int mouseX, int mouseY) {
        return null;
    }
}

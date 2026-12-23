package legacyconnector.v1_12_2.mezz.jei.gui.overlay;

/** JEI 4's (1.12.2) ingredient list beside the screen; plugins cast the runtime's overlay to it. The bridge's overlay is one. */
public abstract class IngredientListOverlay implements legacyconnector.v1_12_2.mezz.jei.api.IIngredientListOverlay {
    /** Whether the search field has the keyboard. */
    @Override
    public boolean hasKeyboardFocus() {
        return false;
    }
}

package legacyconnector.v1_12_2.mezz.jei.api;

/** JEI 4 API: the ingredient list on the side of the screen. Legacy plugins run on the modern JEI through dev.modding.legacyconnector.compat.jei.Jei1122Bridge. */
public interface IIngredientListOverlay {
    Object getIngredientUnderMouse();
    default boolean isListDisplayed() {
        return true;
    }

    /** Whether the search field has the keyboard (mods leave their own key handling to it then). */
    default boolean hasKeyboardFocus() {
        return false;
    }
}

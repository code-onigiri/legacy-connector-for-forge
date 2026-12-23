package legacyconnector.v1_12_2.mezz.jei.api;

/** JEI 4 (1.12.2): the bookmark list beside the screen. */
public interface IBookmarkOverlay {
    /** The ingredient under the mouse in the bookmark list, or null. */
    Object getIngredientUnderMouse();
}

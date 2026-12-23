package legacyconnector.v1_12_2.mezz.jei.input;

/** JEI 4's input handler; plugins read its bookmark list by reflection ({@code Internal.inputHandler.bookmarkList}). */
public class InputHandler {
    private final legacyconnector.v1_12_2.mezz.jei.bookmarks.BookmarkList bookmarkList = new legacyconnector.v1_12_2.mezz.jei.bookmarks.BookmarkList();

    public legacyconnector.v1_12_2.mezz.jei.bookmarks.BookmarkList mcc$bookmarkList() {
        return bookmarkList;
    }
}

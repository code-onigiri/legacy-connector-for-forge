package legacyconnector.v1_12_2.mezz.jei.bookmarks;

/**
 * JEI 4's bookmark list. Adding runs the modern JEI's own bookmark action for the ingredient (as its bookmark key does over that ingredient):
 * it is added when not bookmarked yet; false when it was already, or JEI is not there.
 */
public class BookmarkList {
    public boolean add(Object ingredient) {
        if (ingredient == null || !legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.isModLoaded("jei")) return false;
        try {
            return dev.modding.legacyconnector.compat.jei.Jei1122Bridge.mcc$bookmark(ingredient);
        } catch (LinkageError e) {
            return false;
        }
    }
}

package legacyconnector.v1_12_2.mcp.mobius.waila.cbcore;

/** Waila 1.12's copy of CodeChickenCore's translation helper: add-ons translate their tooltip lines through it. */
public class LangUtil {
    /** The key translated with the game's language and formatted with the arguments (the key itself when it has no translation). */
    public static String translateG(String key, Object... params) {
        if (key == null) return null;
        return legacyconnector.v1_12_2.net.minecraft.util.text.translation.I18n.translateToLocalFormatted(key, params);
    }
}

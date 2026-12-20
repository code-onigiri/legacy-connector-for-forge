package legacyconnector.v1_7_10.codechicken.nei.recipe;

import java.util.ArrayList;

/**
 * NEI's crafting recipe lookup screen. Under JEI the lookup is JEI's: opening one for an item or fluid shows that ingredient's recipes in the
 * recipe viewer (false when no viewer is up or nothing could be shown).
 */
public class GuiCraftingRecipe {
    public static ArrayList<ICraftingHandler> craftinghandlers = new ArrayList<>();
    public static ArrayList<ICraftingHandler> serialCraftingHandlers = new ArrayList<>();

    public static boolean openRecipeGui(String outputId, Object... results) {
        return dev.modding.legacyconnector.compat.nei.NeiBridge.openLookup(false, results);
    }

    public static void registerRecipeHandler(ICraftingHandler handler) {
        craftinghandlers.add(handler);
        dev.modding.legacyconnector.compat.nei.NeiBridge.registerCraftingHandler(handler);
    }
}

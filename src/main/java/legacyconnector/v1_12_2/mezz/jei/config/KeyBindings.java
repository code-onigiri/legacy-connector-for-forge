package legacyconnector.v1_12_2.mezz.jei.config;

/**
 * JEI 4's (1.12.2) key bindings, which plugins read to react to JEI's keys in their own screens (show recipes, show uses, bookmark the
 * ingredient under the mouse). Each is the modern JEI's own key mapping of the same name, so a rebinding in the controls applies to both; read
 * the first time a mod asks, when JEI's mappings are registered.
 */
@legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.SideOnly(legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.CLIENT)
public final class KeyBindings {
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding toggleOverlay = find("key.jei.toggleOverlay");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding focusSearch = find("key.jei.focusSearch");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding toggleCheatMode = find("key.jei.toggleCheatMode");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding toggleEditMode = find("key.jei.toggleEditMode");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding toggleBookmarkOverlay = find("key.jei.toggleBookmarkOverlay");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding showRecipe = find("key.jei.showRecipe");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding showUses = find("key.jei.showUses");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding recipeBack = find("key.jei.recipeBack");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding previousPage = find("key.jei.previousPage");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding nextPage = find("key.jei.nextPage");
    public static final legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding bookmark = find("key.jei.bookmark");

    private KeyBindings() {
    }

    private static legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding find(String name) {
        var options = net.minecraft.client.Minecraft.getInstance().options;
        if (options != null) {
            for (var mapping : options.keyMappings) {
                if (name.equals(mapping.getName())) return legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding.mcc$vanilla(mapping);
            }
        }
        // the modern JEI is missing or renamed the key: an unbound one, which never matches
        return new legacyconnector.v1_12_2.net.minecraft.client.settings.KeyBinding(name, 0, "jei");
    }
}

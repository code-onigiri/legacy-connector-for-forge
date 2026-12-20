package legacyconnector.v1_7_10.cpw.mods.fml.client;

import legacyconnector.v1_7_10.net.minecraft.client.gui.GuiScreen;

/** FML's mod list; displaying it opens NeoForge's mod list (see ClientGui). Mods subclass it for their own mod lists. */
public class GuiModList extends GuiScreen {
    protected GuiScreen mainMenu;
    // FML's list state (mods read and set it by reflection to add entries or pick a mod; the screen shown is NeoForge's list)
    private java.util.ArrayList<legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer> mods =
            new java.util.ArrayList<>(legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.instance().getModList());
    private Object modList;
    private int selected = -1;
    private legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer selectedMod;
    private int listWidth;

    public GuiModList(GuiScreen mainMenu) {
        this.mainMenu = mainMenu;
    }

    public GuiScreen mcc$parent() {
        return mainMenu;
    }
}

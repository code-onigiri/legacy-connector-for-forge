package legacyconnector.v1_12_2.mezz.jei.api.gui;

/** JEI 4 (1.12.2): a screen's GUI rectangle and the screen size. */
public interface IGuiProperties {
    Class<? extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen> getGuiClass();

    int getGuiLeft();

    int getGuiTop();

    int getGuiXSize();

    int getGuiYSize();

    int getScreenWidth();

    int getScreenHeight();
}

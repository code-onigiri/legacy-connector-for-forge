package legacyconnector.v1_12_2.net.minecraft.client.gui;

/** The skin customization screen (cape and model parts); displaying it shows the modern one with the open screen as its parent. */
public class GuiCustomizeSkin extends GuiScreen implements MccParented {
    private final GuiScreen parentScreen;

    public GuiCustomizeSkin(GuiScreen parentScreenIn) {
        this.parentScreen = parentScreenIn;
    }

    @Override
    public GuiScreen mcc$parent() {
        return parentScreen;
    }
}

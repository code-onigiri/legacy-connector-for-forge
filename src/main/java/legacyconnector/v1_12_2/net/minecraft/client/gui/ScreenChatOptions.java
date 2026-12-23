package legacyconnector.v1_12_2.net.minecraft.client.gui;

/** The chat settings screen; displaying it shows the modern one with the open screen as its parent. */
public class ScreenChatOptions extends GuiScreen implements MccParented {
    private final GuiScreen parentScreen;

    public ScreenChatOptions(GuiScreen parentScreenIn, legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings gameSettingsIn) {
        this.parentScreen = parentScreenIn;
    }

    @Override
    public GuiScreen mcc$parent() {
        return parentScreen;
    }
}

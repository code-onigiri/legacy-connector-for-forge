package legacyconnector.v1_12_2.net.minecraft.client.gui;

/** The snooper settings screen (1.12's usage data); displaying it shows the modern telemetry screen, its successor, with the open screen as its parent. */
public class GuiSnooper extends GuiScreen implements MccParented {
    private final GuiScreen parentScreen;

    public GuiSnooper(GuiScreen parentScreenIn, legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings gameSettingsIn) {
        this.parentScreen = parentScreenIn;
    }

    @Override
    public GuiScreen mcc$parent() {
        return parentScreen;
    }
}

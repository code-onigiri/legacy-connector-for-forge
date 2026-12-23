package legacyconnector.v1_12_2.net.minecraft.client.gui;

import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;

/**
 * The GUI size: the window size divided by the GUI scale. The scale comes from the {@code guiScale} legacy code sees (1.12 computed it from the
 * field: a mod that sets 0 and builds one reads the largest scale that fits, Botania's book), through the modern window's own rule.
 */
public class ScaledResolution {
    private final double scaledWidthD;
    private final double scaledHeightD;
    private final int scaledWidth;
    private final int scaledHeight;
    private final int scaleFactor;

    public ScaledResolution(Minecraft mc) {
        var window = net.minecraft.client.Minecraft.getInstance().getWindow();
        int factor;
        try {
            factor = window.calculateScale(legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings.mcc$legacyGuiScale(),
                    net.minecraft.client.Minecraft.getInstance().options.forceUnicodeFont().get());
        } catch (RuntimeException | LinkageError e) {
            factor = (int) Math.round(window.getGuiScale());
        }
        this.scaleFactor = Math.max(1, factor);
        this.scaledWidthD = (double) window.getWidth() / (double) scaleFactor;
        this.scaledHeightD = (double) window.getHeight() / (double) scaleFactor;
        this.scaledWidth = (int) Math.ceil(scaledWidthD);
        this.scaledHeight = (int) Math.ceil(scaledHeightD);
    }

    public int getScaledWidth() {
        return scaledWidth;
    }

    public int getScaledHeight() {
        return scaledHeight;
    }

    public double getScaledWidth_double() {
        return scaledWidthD;
    }

    public double getScaledHeight_double() {
        return scaledHeightD;
    }

    public int getScaleFactor() {
        return scaleFactor;
    }
}

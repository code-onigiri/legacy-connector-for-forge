package legacyconnector.v1_12_2.mezz.jei.api.gui;

/** JEI 4 (1.12.2): where a screen's GUI sits, so JEI's overlay goes beside it; null hides the overlay on that screen. */
public interface IGuiScreenHandler<T extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen> extends java.util.function.Function<T, IGuiProperties> {
    @Override
    IGuiProperties apply(T guiScreen);
}

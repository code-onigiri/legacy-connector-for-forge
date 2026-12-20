package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IOverlayStyle {
    IOverlayStyle borderOffset(int offset);

    int getBorderOffset();

    IOverlayStyle borderThickness(int thickness);

    int getBorderThickness();

    IOverlayStyle borderColor(int color);

    int getBorderColor();

    IOverlayStyle boxColor(int color);

    int getBoxColor();

    IOverlayStyle location(int leftX, int topY, int rightX, int bottomY);

    int getLeftX();

    int getRightX();

    int getTopY();

    int getBottomY();
}

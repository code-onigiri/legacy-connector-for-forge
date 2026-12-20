package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IIconStyle {
    IIconStyle width(int w);

    IIconStyle height(int h);

    int getWidth();

    int getHeight();

    IIconStyle textureWidth(int w);

    IIconStyle textureHeight(int h);

    int getTextureWidth();

    int getTextureHeight();
}

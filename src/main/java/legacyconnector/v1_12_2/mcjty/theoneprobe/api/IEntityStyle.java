package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IEntityStyle {
    IEntityStyle width(int w);

    IEntityStyle height(int h);

    IEntityStyle scale(float s);

    int getWidth();

    int getHeight();

    float getScale();
}

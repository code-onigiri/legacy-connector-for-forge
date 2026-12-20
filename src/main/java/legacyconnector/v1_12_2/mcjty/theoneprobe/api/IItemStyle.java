package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IItemStyle {
    IItemStyle width(int w);

    IItemStyle height(int h);

    int getWidth();

    int getHeight();
}

package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface ILayoutStyle {
    ILayoutStyle borderColor(Integer c);

    ILayoutStyle spacing(int f);

    ILayoutStyle alignment(ElementAlignment alignment);

    Integer getBorderColor();

    int getSpacing();

    ElementAlignment getAlignment();
}

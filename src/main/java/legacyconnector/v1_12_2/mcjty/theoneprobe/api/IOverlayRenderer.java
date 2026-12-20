package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IOverlayRenderer {
    IOverlayStyle createDefaultStyle();

    IProbeInfo createProbeInfo();

    void render(IOverlayStyle style, IProbeInfo probeInfo);
}

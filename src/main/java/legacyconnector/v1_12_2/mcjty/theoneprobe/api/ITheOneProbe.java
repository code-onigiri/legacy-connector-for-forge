package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface ITheOneProbe {
    void registerProvider(IProbeInfoProvider provider);

    void registerEntityProvider(IProbeInfoEntityProvider provider);

    int registerElementFactory(IElementFactory factory);

    IElementFactory getElementFactory(int id);

    IOverlayRenderer getOverlayRenderer();

    IProbeConfig createProbeConfig();

    void registerProbeConfigProvider(IProbeConfigProvider provider);

    void registerBlockDisplayOverride(IBlockDisplayOverride override);

    void registerEntityDisplayOverride(IEntityDisplayOverride override);
}

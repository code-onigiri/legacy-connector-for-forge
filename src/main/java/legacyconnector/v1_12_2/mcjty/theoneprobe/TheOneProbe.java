package legacyconnector.v1_12_2.mcjty.theoneprobe;

import legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.TheOneProbeImp;

/** TOP's mod class: some mods register their providers straight on {@code theOneProbeImp} instead of through the IMC callback. */
public class TheOneProbe {
    public static final String MODID = "theoneprobe";
    public static org.apache.logging.log4j.Logger logger = org.apache.logging.log4j.LogManager.getLogger("TheOneProbe");
    public static TheOneProbeImp theOneProbeImp = new TheOneProbeImp();
}

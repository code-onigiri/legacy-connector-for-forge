package legacyconnector.v1_12_2.mcjty.theoneprobe.config;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IProbeConfig;
import legacyconnector.v1_12_2.mcjty.theoneprobe.api.NumberFormat;
import legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.ProbeConfig;

/** TOP's settings, at the values a default install had (the fields mods read for their bar colours and formats). */
public class Config {
    public static int rfbarFilledColor = 0xffdd0000;
    public static int rfbarAlternateFilledColor = 0xff430000;
    public static int rfbarBorderColor = 0xff555555;
    public static NumberFormat rfFormat = NumberFormat.COMPACT;
    public static int tankbarFilledColor = 0xff0000dd;
    public static int tankbarAlternateFilledColor = 0xff000043;
    public static int tankbarBorderColor = 0xff555555;
    public static NumberFormat tankFormat = NumberFormat.COMPACT;
    public static int chestContentsBorderColor = 0xff006699;
    public static boolean compactEqualStacks = true;
    public static boolean harvestStyleVanilla = true;
    public static int needsProbe = 0;
    public static boolean extendedInMain = false;

    private static final ProbeConfig DEFAULT = new ProbeConfig();
    private static final ProbeConfig REAL = new ProbeConfig();

    public static ProbeConfig getDefaultConfig() {
        return DEFAULT;
    }

    public static IProbeConfig getRealConfig() {
        return REAL;
    }
}

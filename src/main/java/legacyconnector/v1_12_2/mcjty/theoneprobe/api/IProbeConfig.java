package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IProbeConfig {
    enum ConfigMode {
        NOT,
        NORMAL,
        EXTENDED
    }

    IProbeConfig setRFMode(int mode);

    int getRFMode();

    IProbeConfig setTankMode(int mode);

    int getTankMode();

    IProbeConfig showLeverSetting(ConfigMode mode);

    ConfigMode getShowLeverSetting();

    IProbeConfig showHorseStatSetting(ConfigMode mode);

    ConfigMode getHorseStatSetting();

    IProbeConfig showAnimalOwnerSetting(ConfigMode mode);

    ConfigMode getAnimalOwnerSetting();

    IProbeConfig showBrewStandSetting(ConfigMode mode);

    ConfigMode getShowBrewStandSetting();

    IProbeConfig showMobSpawnerSetting(ConfigMode mode);

    ConfigMode getShowMobSpawnerSetting();

    IProbeConfig showTankSetting(ConfigMode mode);

    ConfigMode getShowTankSetting();

    IProbeConfig showModName(ConfigMode mode);

    ConfigMode getShowModName();

    IProbeConfig showHarvestLevel(ConfigMode mode);

    ConfigMode getShowHarvestLevel();

    IProbeConfig showCanBeHarvested(ConfigMode mode);

    ConfigMode getShowCanBeHarvested();

    IProbeConfig showCropPercentage(ConfigMode mode);

    ConfigMode getShowCropPercentage();

    IProbeConfig showChestContents(ConfigMode mode);

    ConfigMode getShowChestContents();

    IProbeConfig showChestContentsDetailed(ConfigMode mode);

    ConfigMode getShowChestContentsDetailed();

    IProbeConfig showRedstone(ConfigMode mode);

    ConfigMode getShowRedstone();

    IProbeConfig showMobHealth(ConfigMode mode);

    ConfigMode getShowMobHealth();

    IProbeConfig showMobGrowth(ConfigMode mode);

    ConfigMode getShowMobGrowth();

    IProbeConfig showMobPotionEffects(ConfigMode mode);

    ConfigMode getShowMobPotionEffects();

    IProbeConfig showSilverfish(ConfigMode mode);

    ConfigMode getShowSilverfish();
}

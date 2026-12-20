package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public interface IProgressStyle {
    IProgressStyle borderColor(int c);

    IProgressStyle backgroundColor(int c);

    IProgressStyle filledColor(int c);

    IProgressStyle alternateFilledColor(int c);

    IProgressStyle showText(boolean s);

    IProgressStyle numberFormat(NumberFormat f);

    IProgressStyle prefix(String prefix);

    IProgressStyle suffix(String suffix);

    IProgressStyle width(int w);

    IProgressStyle height(int h);

    IProgressStyle lifeBar(boolean l);

    IProgressStyle armorBar(boolean l);

    int getBorderColor();

    int getBackgroundColor();

    int getFilledColor();

    int getAlternatefilledColor();

    boolean isShowText();

    NumberFormat getNumberFormat();

    String getPrefix();

    String getSuffix();

    int getWidth();

    int getHeight();

    boolean isLifeBar();

    boolean isArmorBar();
}

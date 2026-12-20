package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color;

public enum ColorChannel {
    RED_CHANNEL(8),
    GREEN_CHANNEL(4),
    BLUE_CHANNEL(0);

    private final int shift;

    ColorChannel(int shift) {
        this.shift = shift;
    }

    public int componentFromColor(short color) {
        return color >>> shift & 15;
    }

    @Override
    public String toString() {
        return name().substring(0, name().indexOf('_')).toLowerCase(java.util.Locale.ROOT);
    }
}

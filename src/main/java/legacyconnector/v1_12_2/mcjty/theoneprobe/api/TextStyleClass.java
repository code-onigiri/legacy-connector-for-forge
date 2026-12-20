package legacyconnector.v1_12_2.mcjty.theoneprobe.api;

/** The One Probe 1.12.2 API (mcjty.theoneprobe.api): re-implemented in the shim; the probe info is shown through Jade. */
public enum TextStyleClass {
    MODNAME("m", "ModName"),
    NAME("n", "Name"),
    INFO("i", "Info"),
    INFOIMP("I", "InfoImportant"),
    WARNING("w", "Warning"),
    ERROR("e", "Error"),
    OBSOLETE("O", "Obsolete"),
    LABEL("l", "Label"),
    OK("o", "Ok"),
    PROGRESS("p", "Progress");

    private final String code;
    private final String readableName;

    TextStyleClass(String code, String readableName) {
        this.code = code;
        this.readableName = readableName;
    }

    public String getCode() {
        return code;
    }

    public String getReadableName() {
        return readableName;
    }

    /** The marker mods put in front of a text to style it ({@code {=i=}text}): TOP's own wire format. */
    @Override
    public String toString() {
        return "{=" + code + "=}";
    }
}

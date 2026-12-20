package legacyconnector.v1_12_2.paulscode.sound;

/** A sound system error and its type. */
public class SoundSystemException extends Exception {
    public static final int ERROR_NONE = 0;
    public static final int UNKNOWN_ERROR = 1;
    public static final int NULL_PARAMETER = 2;
    public static final int CLASS_TYPE_MISMATCH = 3;
    public static final int LIBRARY_NULL = 4;
    public static final int LIBRARY_TYPE = 5;
    private final int myType;

    public SoundSystemException(String message) {
        this(message, UNKNOWN_ERROR);
    }

    public SoundSystemException(String message, int type) {
        super(message);
        this.myType = type;
    }

    public int getType() {
        return myType;
    }
}

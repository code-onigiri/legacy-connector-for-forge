package legacyconnector.v1_12_2.paulscode.sound;

/** A queued sound system command and its arguments ({@link SoundSystem#CommandQueue} runs it). */
public class CommandObject {
    public static final int INITIALIZE = 1;
    public static final int LOAD_SOUND = 2;
    public static final int LOAD_DATA = 3;
    public static final int UNLOAD_SOUND = 4;
    public static final int QUEUE_SOUND = 5;
    public static final int DEQUEUE_SOUND = 6;
    public static final int FADE_OUT = 7;
    public static final int FADE_OUT_IN = 8;
    public static final int CHECK_FADE_VOLUMES = 9;
    public static final int NEW_SOURCE = 10;
    public static final int RAW_DATA_STREAM = 11;
    public static final int QUICK_PLAY = 12;
    public static final int SET_POSITION = 13;
    public static final int SET_VOLUME = 14;
    public static final int SET_PITCH = 15;
    public static final int SET_PRIORITY = 16;
    public static final int SET_LOOPING = 17;
    public static final int SET_ATTENUATION = 18;
    public static final int SET_DIST_OR_ROLL = 19;
    public static final int CHANGE_DOPPLER_FACTOR = 20;
    public static final int CHANGE_DOPPLER_VELOCITY = 21;
    public static final int SET_VELOCITY = 22;
    public static final int SET_LISTENER_VELOCITY = 23;
    public static final int PLAY = 24;
    public static final int FEED_RAW_AUDIO_DATA = 25;
    public static final int PAUSE = 26;
    public static final int STOP = 27;
    public static final int REWIND = 28;
    public static final int FLUSH = 29;
    public static final int CULL = 30;
    public static final int ACTIVATE = 31;
    public static final int SET_TEMPORARY = 32;
    public static final int REMOVE_SOURCE = 33;
    public static final int MOVE_LISTENER = 34;
    public static final int SET_LISTENER_POSITION = 35;
    public static final int TURN_LISTENER = 36;
    public static final int SET_LISTENER_ANGLE = 37;
    public static final int SET_LISTENER_ORIENTATION = 38;
    public static final int SET_MASTER_VOLUME = 39;
    public static final int NEW_LIBRARY = 40;

    public byte[] buffer;
    public int[] intArgs;
    public float[] floatArgs;
    public long[] longArgs;
    public boolean[] boolArgs;
    public String[] stringArgs;
    public Class[] classArgs;
    public Object[] objectArgs;
    public int Command;

    public CommandObject(int cmd) {
        Command = cmd;
    }

    public CommandObject(int cmd, int i) {
        Command = cmd;
        intArgs = new int[] {i};
    }

    public CommandObject(int cmd, Class c) {
        Command = cmd;
        classArgs = new Class[] {c};
    }

    public CommandObject(int cmd, float f) {
        Command = cmd;
        floatArgs = new float[] {f};
    }

    public CommandObject(int cmd, String s) {
        Command = cmd;
        stringArgs = new String[] {s};
    }

    public CommandObject(int cmd, Object o) {
        Command = cmd;
        objectArgs = new Object[] {o};
    }

    public CommandObject(int cmd, String s, Object o) {
        Command = cmd;
        stringArgs = new String[] {s};
        objectArgs = new Object[] {o};
    }

    public CommandObject(int cmd, String s, byte[] buffer) {
        Command = cmd;
        stringArgs = new String[] {s};
        this.buffer = buffer;
    }

    public CommandObject(int cmd, String s, Object o, long l) {
        Command = cmd;
        stringArgs = new String[] {s};
        objectArgs = new Object[] {o};
        longArgs = new long[] {l};
    }

    public CommandObject(int cmd, String s, Object o, long l1, long l2) {
        Command = cmd;
        stringArgs = new String[] {s};
        objectArgs = new Object[] {o};
        longArgs = new long[] {l1, l2};
    }

    public CommandObject(int cmd, String s1, String s2) {
        Command = cmd;
        stringArgs = new String[] {s1, s2};
    }

    public CommandObject(int cmd, String s, int i) {
        Command = cmd;
        stringArgs = new String[] {s};
        intArgs = new int[] {i};
    }

    public CommandObject(int cmd, String s, float f) {
        Command = cmd;
        stringArgs = new String[] {s};
        floatArgs = new float[] {f};
    }

    public CommandObject(int cmd, String s, boolean b) {
        Command = cmd;
        stringArgs = new String[] {s};
        boolArgs = new boolean[] {b};
    }

    public CommandObject(int cmd, float f1, float f2, float f3) {
        Command = cmd;
        floatArgs = new float[] {f1, f2, f3};
    }

    public CommandObject(int cmd, String s, float f1, float f2, float f3) {
        Command = cmd;
        stringArgs = new String[] {s};
        floatArgs = new float[] {f1, f2, f3};
    }

    public CommandObject(int cmd, float f1, float f2, float f3, float f4, float f5, float f6) {
        Command = cmd;
        floatArgs = new float[] {f1, f2, f3, f4, f5, f6};
    }

    public CommandObject(int cmd, boolean b1, boolean b2, boolean b3, String s, Object o, float f1, float f2, float f3, int i, float f4) {
        Command = cmd;
        boolArgs = new boolean[] {b1, b2, b3};
        stringArgs = new String[] {s};
        objectArgs = new Object[] {o};
        floatArgs = new float[] {f1, f2, f3, f4};
        intArgs = new int[] {i};
    }

    public CommandObject(int cmd, boolean b1, boolean b2, boolean b3, String s, Object o, float f1, float f2, float f3, int i, float f4, boolean b4) {
        Command = cmd;
        boolArgs = new boolean[] {b1, b2, b3, b4};
        stringArgs = new String[] {s};
        objectArgs = new Object[] {o};
        floatArgs = new float[] {f1, f2, f3, f4};
        intArgs = new int[] {i};
    }

    public CommandObject(int cmd, Object o, boolean b, String s, float f1, float f2, float f3, int i, float f4) {
        Command = cmd;
        objectArgs = new Object[] {o};
        boolArgs = new boolean[] {b};
        stringArgs = new String[] {s};
        floatArgs = new float[] {f1, f2, f3, f4};
        intArgs = new int[] {i};
    }
}

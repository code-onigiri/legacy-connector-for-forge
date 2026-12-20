package legacyconnector.v1_12_2.net.minecraftforge.fml.client;

/**
 * FML's loading splash. Mods paused it to show their own windows or use the GL context while loading; the modern game's loading
 * overlay needs neither, so pausing and resuming do nothing.
 */
public class SplashProgress {
    // FML's splash state, read by reflection by mods that draw their own loading screen: the splash thread never runs here
    // (enabled false, no thread, done), and its lock and GL mutex are free, so such mods take their non-splash path or draw unhindered.
    private static final java.util.concurrent.locks.Lock lock = new java.util.concurrent.locks.ReentrantLock(true);
    static final java.util.concurrent.Semaphore mutex = new java.util.concurrent.Semaphore(1);
    private static volatile boolean pause = false;
    private static volatile boolean done = true;
    private static Thread thread;
    private static volatile Throwable threadError;
    private static boolean enabled = false;
    private static boolean rotate = false;
    private static int logoOffset;
    private static int backgroundColor = 0xFFFFFF;
    private static int fontColor = 0x000000;
    private static int barBorderColor = 0xC0C0C0;
    private static int barColor = 0xCB3D35;
    private static int barBackgroundColor = 0xFFFFFF;
    private static boolean showMemory = true;
    private static int memoryGoodColor = 0x78CB34;
    private static int memoryWarnColor = 0xE6E84A;
    private static int memoryLowColor = 0xE42F2F;

    public static void pause() {
    }

    public static void resume() {
    }

    public static void start() {
    }

    public static void finish() {
    }
}

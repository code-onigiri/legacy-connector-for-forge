package legacyconnector.v1_12_2.net.minecraft.entity.boss;

/**
 * 1.8: the one boss the HUD bar shows. A boss's renderer sets it on every frame, and HUD mods read it; the bar itself is a modern boss bar
 * (see {@code core/client/BossStatusBar}), which also fills these fields from the game's own boss bars.
 */
public final class BossStatus {
    public static float healthScale;
    public static int statusBarTime;
    public static String bossName;
    public static boolean hasColorModifier;

    private BossStatus() {}

    public static void setBossStatus(IBossDisplayData displayData, boolean hasColorModifierIn) {
        float max = displayData.getMaxHealth();
        healthScale = max <= 0 ? 0 : displayData.getHealth() / max;
        statusBarTime = 100;
        var name = displayData.getDisplayName();
        bossName = name == null ? "" : name.getFormattedText();
        hasColorModifier = hasColorModifierIn;
    }
}

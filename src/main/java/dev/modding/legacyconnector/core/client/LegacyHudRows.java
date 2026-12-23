package dev.modding.legacyconnector.core.client;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The room the status rows above the hotbar take, as Forge's {@code GuiIngameForge} (1.7.10 to 1.12.2) added it to {@code left_height} and
 * {@code right_height} before it posted each row's Post event. Overlays stack their own rows on these numbers.
 */
public final class LegacyHudRows {
    private LegacyHudRows() {}

    /** The armour row: counted whether or not armour is worn. */
    public static final int ARMOR = 10;

    /** The rows of hearts, which move closer together the more there are. */
    public static int health(float max, float absorption) {
        int rows = (int) Math.ceil((max + absorption) / 2.0F / 10.0F);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        return rows * rowHeight + (rowHeight != 10 ? 10 - rowHeight : 0);
    }

    /** The mount's hearts: a row per ten, at most three. */
    public static int mountHealth(float max) {
        int hearts = Math.min((int) (max + 0.5F) / 2, 30);
        return (hearts + 9) / 10 * 10;
    }

    public static int health(Player player) {
        return health(player.getMaxHealth(), player.getAbsorptionAmount());
    }

    /** The food row, whose place a living mount's hearts take. */
    public static int food(Player player) {
        return player.getVehicle() instanceof LivingEntity ? 0 : 10;
    }

    public static int mountHealth(Player player) {
        return player.getVehicle() instanceof LivingEntity mount ? mountHealth(mount.getMaxHealth()) : 0;
    }

    /** The bubbles: under water, and in the modern game also while the breath comes back. */
    public static int air(Player player) {
        return player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply() ? 10 : 0;
    }
}

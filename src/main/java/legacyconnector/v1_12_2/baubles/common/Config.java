package legacyconnector.v1_12_2.baubles.common;

/**
 * Baubles' client settings that add-ons read (Baubles 1.12: {@code baubles.common.Config}). Curios renders the worn items itself; add-ons
 * that draw their bauble on the player test {@link #renderBaubles} first, so it keeps Baubles' default (on).
 */
public class Config {
    public static boolean renderBaubles = true;
}

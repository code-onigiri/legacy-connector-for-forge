package legacyconnector.v1_12_2.net.minecraft.entity.boss;

import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;

/** 1.8: something whose health the boss bar shows ({@link BossStatus}; 1.9 replaced it by server side boss bars). */
public interface IBossDisplayData {
    float getMaxHealth();

    float getHealth();

    /** The boss bar's title. */
    ITextComponent getDisplayName();
}

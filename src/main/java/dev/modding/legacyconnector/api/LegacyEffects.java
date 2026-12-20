package dev.modding.legacyconnector.api;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import dev.modding.legacyconnector.api.internal.Hosting;

/** Status effects by their legacy numeric ids (API 0.5). */
public final class LegacyEffects {
    private LegacyEffects() {}

    /**
     * The modern effect a legacy potion id stands for (vanilla's ids 1-23 and the ids legacy mods registered), or {@code null} when the id
     * is unused. 1.7.10 family only; other versions answer {@code null}.
     */
    public static Holder<MobEffect> byLegacyId(int id, LegacyVersion version) {
        return Hosting.effect(id, version);
    }
}

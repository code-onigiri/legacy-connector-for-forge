package dev.modding.legacyconnector.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
public interface MobEffectDurationAccess {
    @Accessor("duration")
    void legacyconnector$setDuration(int ticks);
}

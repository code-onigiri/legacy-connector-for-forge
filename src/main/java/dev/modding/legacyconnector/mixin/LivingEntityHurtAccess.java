package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The amount of the last hit a living entity took. */
@Mixin(LivingEntity.class)
public interface LivingEntityHurtAccess {
    @Accessor("lastHurt") float legacyconnector$lastHurt();
}

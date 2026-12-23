package dev.modding.legacyconnector.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** {@code LivingEntity.serverAiStep} for the legacy {@code updateEntityActionState}'s super call (a coremod's override dispatched by the swap slot). */
@Mixin(net.minecraft.world.entity.LivingEntity.class)
public interface LivingEntityServerAiStepInvoker {
    @Invoker("serverAiStep")
    void legacyconnector$serverAiStep();
}

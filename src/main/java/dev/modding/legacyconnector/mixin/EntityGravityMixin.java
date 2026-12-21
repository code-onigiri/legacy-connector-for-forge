package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSites.GRAVITY}): 1.7.10 coremods that changed the gravity constant of an entity's movement are called
 * here. Without the hook list: MOD-SPECIFIC COMPAT (Fisk's Superheroes): its coremod scaled the gravity constant of every entity with
 * {@code ASMHooks.getEntityGravity} (Moon and Quantum Realm gravity, gravity manipulation). See
 * {@code compat.fiskheroes.FiskHeroesHooks}; a no-op without the mod.
 */
@Mixin(Entity.class)
public abstract class EntityGravityMixin {
    /** Coremod hook site (generic, {@code CoremodSites.STEP_DISTANCE}): the length of a footstep (the 1 of {@code distance + 1} in 1.7.10's {@code moveEntity}). */
    @Inject(method = "nextStep", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodStepDistance(CallbackInfoReturnable<Float> cir) {
        if (!dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.STEP_DISTANCE.listed()) return;
        float next = cir.getReturnValueF();
        float changed = dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.stepDistance((Entity) (Object) this, next);
        if (changed != next) cir.setReturnValue(changed);
    }

    /** Coremod hook site (generic, {@code CoremodSites.SPRINT_PARTICLES}): 1.7.10 coremods changed the sprint check of the particles in {@code onEntityUpdate}. */
    @Inject(method = "canSpawnSprintParticle", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodSprintParticles(CallbackInfoReturnable<Boolean> cir) {
        if (!dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.SPRINT_PARTICLES.listed()) return;
        boolean sprinting = cir.getReturnValueZ();
        boolean changed = dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.sprintParticles((Entity) (Object) this, sprinting);
        if (changed != sprinting) cir.setReturnValue(changed);
    }
}

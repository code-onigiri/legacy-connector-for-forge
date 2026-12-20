package dev.modding.legacyconnector.v1_7_10.entity;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.living.LivingDamageEvent;

/**
 * 1.7.10 arrows a mod shoots as plain {@code EntityArrow}s are real modern arrows (VanillaEntities). Their knockback strength
 * ({@code setKnockbackStrength}, 1.7.10's Punch) has no place on a modern arrow, whose knockback comes from the bow's enchantments: it is
 * kept in the arrow's persistent data and applied here as 1.7.10's arrow applied it.
 */
public final class VanillaArrows1710 {
    private VanillaArrows1710() {}

    public static void register(IEventBus bus) {
        bus.addListener((LivingDamageEvent e) -> {
            if (!(e.getSource().getDirectEntity() instanceof AbstractArrow arrow)) return;
            int strength = arrow.getPersistentData().getInt(legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.mcc$KNOCKBACK);
            if (strength <= 0) return;
            var motion = arrow.getDeltaMovement();
            double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            if (horizontal <= 0.0D) return;
            e.getEntity().push(motion.x * strength * 0.6000000238418579D / horizontal, 0.1D, motion.z * strength * 0.6000000238418579D / horizontal);
            e.getEntity().hurtMarked = true;
        });
    }
}

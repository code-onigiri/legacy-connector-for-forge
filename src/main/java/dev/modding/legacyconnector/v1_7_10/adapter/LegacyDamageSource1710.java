package dev.modding.legacyconnector.v1_7_10.adapter;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * A modern damage source made from a mod's own legacy damage source (a subclass, or a custom damage type string). It keeps the
 * modern type the layer picked for the damage maths and answers the death message the way the legacy source does
 * ({@code getDeathMessage(victim)}: custom subclasses override it, plain custom types name {@code death.attack.<type>}),
 * and hands the legacy source back to legacy code instead of a re-wrapped copy.
 */
public final class LegacyDamageSource1710 extends DamageSource {
    private final legacyconnector.v1_7_10.net.minecraft.util.DamageSource legacy;

    public LegacyDamageSource1710(DamageSource base, legacyconnector.v1_7_10.net.minecraft.util.DamageSource legacy) {
        super(base.typeHolder(), base.getDirectEntity(), base.getEntity(), base.sourcePositionRaw());
        this.legacy = legacy;
    }

    public legacyconnector.v1_7_10.net.minecraft.util.DamageSource legacy() {
        return legacy;
    }

    @Override
    public Component getLocalizedDeathMessage(LivingEntity victim) {
        try {
            var victimView = dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(victim);
            if (victimView instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase living) {
                var message = legacy.getDeathMessage(living);
                if (message != null) return message.mcc$toModern();
            }
        } catch (RuntimeException | LinkageError e) {
            // the mod's override failed: the modern message of the picked type
        }
        return super.getLocalizedDeathMessage(victim);
    }
}

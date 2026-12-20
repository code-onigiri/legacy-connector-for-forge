package dev.modding.legacyconnector.core;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.WalkAnimationState;
import dev.modding.legacyconnector.mixin.WalkAnimationAccess;

/**
 * The legacy {@code limbSwing}, {@code limbSwingAmount} and {@code prevLimbSwingAmount} fields of {@code EntityLivingBase} are the modern
 * {@link WalkAnimationState} (position, speed, previous speed): 1.7.10 and 1.12.2 vanilla wrote them at the end of
 * {@code moveEntityWithHeading}, the same formula as {@code LivingEntity.calculateEntityAnimation}. A mod whose movement override never
 * reaches the base writes them itself, so its values land in the state every renderer, Jade and the legacy renderers read.
 */
public final class LimbSwing {
    private LimbSwing() {}

    private static WalkAnimationAccess access(LivingEntity l) {
        return (WalkAnimationAccess) (Object) l.walkAnimation;
    }

    public static float swing(LivingEntity l) {
        return access(l).legacyconnector$position();
    }

    public static void swing(LivingEntity l, float v) {
        access(l).legacyconnector$position(v);
        touched(l);
    }

    public static float amount(LivingEntity l) {
        return l.walkAnimation.speed();
    }

    public static void amount(LivingEntity l, float v) {
        l.walkAnimation.setSpeed(v);
        touched(l);
    }

    public static float prevAmount(LivingEntity l) {
        return access(l).legacyconnector$speedOld();
    }

    public static void prevAmount(LivingEntity l, float v) {
        access(l).legacyconnector$speedOld(v);
        touched(l);
    }

    private static void touched(LivingEntity l) {
        if (l instanceof Touch t) t.mcc$limbTouched();
    }

    /** Implemented by hosts that want to know whether the legacy code advanced the animation itself. */
    public interface Touch {
        void mcc$limbTouched();
    }
}

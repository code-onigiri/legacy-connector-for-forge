package dev.modding.legacyconnector.core;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/** The teleport of legacy endermen (every shim): the modern game's event, which the layers pass on to legacy mods, its landing rules and its sound. */
public final class EnderTeleports {
    private EnderTeleports() {}

    /** @return whether the entity moved: false when a mod cancels the event or there is no free ground at the target */
    public static boolean teleport(LivingEntity entity, double x, double y, double z) {
        if (entity == null) return false;
        var event = net.minecraftforge.event.ForgeEventFactory.onEnderTeleport(entity, x, y, z);
        if (event.isCanceled()) return false;
        double fromX = entity.getX(), fromY = entity.getY(), fromZ = entity.getZ();
        if (!entity.randomTeleport(event.getTargetX(), event.getTargetY(), event.getTargetZ(), true)) return false;
        if (!entity.isSilent()) {
            entity.level().playSound(null, fromX, fromY, fromZ, SoundEvents.ENDERMAN_TELEPORT, entity.getSoundSource(), 1.0F, 1.0F);
            entity.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
        }
        return true;
    }
}

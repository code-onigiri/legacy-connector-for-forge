package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.v1_12_2.entity.Host1122;
import dev.modding.legacyconnector.v1_12_2.entity.HostForwards1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.12's {@code EntityLiving.canBeLeashedTo(player)}: when a player uses a lead on a hosted 1.12 mob whose class overrides it, the mob
 * decides (a boss that cannot be led, a tamed creature only its owner may lead); it is never leashed twice.
 */
@Mixin(Mob.class)
public abstract class EntityLeashHook1122Mixin {
    @Inject(method = "canBeLeashed", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$leashableBy(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (this instanceof Host1122 host) {
            Boolean answer = HostForwards1122.leashableBy(host.mcc$legacy(), player);
            if (answer != null) cir.setReturnValue(answer && !((Mob) (Object) this).isLeashed());
        }
    }
}

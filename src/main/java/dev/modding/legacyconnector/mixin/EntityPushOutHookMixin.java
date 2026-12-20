package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesGen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesGen.PUSH_OUT}): 1.7.10 coremods decided whether Entity.pushOutOfBlocks moved an item or experience orb out
 * of the block it was stuck in (DragonAPI's push-out event). The modern push is moveTowardsClosestSpace: a hook answering true keeps the entity in place.
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class EntityPushOutHookMixin {
    @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodPushOut(double x, double y, double z, CallbackInfo ci) {
        if (!CoremodSitesGen.PUSH_OUT.listed()) return;
        if (CoremodSitesGen.staysInBlock((Entity) (Object) this, x, y, z)) ci.cancel();
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.IN_LAVA}): 1.7.10 coremods counted entities among mod blocks (collision delegates, hot mod
 * fluids) as in lava. Asked once a tick at the start of the entity's base tick; a no-op without such hooks.
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class InLavaHookMixin {
    @Unique private boolean legacyconnector$hookedLava;

    @Inject(method = "baseTick", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodLavaTick(CallbackInfo ci) {
        legacyconnector$hookedLava = CoremodSitesWorld.IN_LAVA.listed() && CoremodSitesWorld.inLava((Entity) (Object) this);
    }

    @ModifyReturnValue(method = "isInLava", at = @At("RETURN"), require = 0)
    private boolean legacyconnector$coremodLava(boolean inLava) {
        return inLava || legacyconnector$hookedLava;
    }
}

package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSites1122.SKY_COLOR}): 1.12.2 coremods put a hook into {@code EntityRenderer.updateFogColor} that answers the
 * sky colour of a world (dimensions with their own sky). A no-op without such a hook. Client only.
 */
@CoremodHook
@Mixin(ClientLevel.class)
public abstract class ClientLevelViewHookMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodSkyColor(Vec3 cameraPos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (!CoremodSites1122.SKY_COLOR.listed()) return;
        Vec3 own = cir.getReturnValue();
        Vec3 changed = CoremodSites1122.viewColor(CoremodSites1122.SKY_COLOR, (ClientLevel) (Object) this, own);
        if (changed != own) cir.setReturnValue(changed);
    }
}

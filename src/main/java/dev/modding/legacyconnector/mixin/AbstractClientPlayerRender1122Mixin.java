package dev.modding.legacyconnector.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122.CAPE}): 1.12.2 coremods answered a player's cape texture (AbstractClientPlayer.getLocationCape).
 * Here a hook's cape reaches the cape texture vanilla's cape and elytra layers read. A no-op without such hooks.
 */
@CoremodHook
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerRender1122Mixin {
    @Inject(method = "getCloakTextureLocation", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodRender1122Cape(CallbackInfoReturnable<ResourceLocation> cir) {
        if (!CoremodSitesRender1122.CAPE.listed()) return;
        ResourceLocation cape = cir.getReturnValue();
        ResourceLocation changed = CoremodSitesRender1122.cape((AbstractClientPlayer) (Object) this, cape);
        if (changed != cape) cir.setReturnValue(changed);
    }
}

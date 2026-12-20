package dev.modding.legacyconnector.mixin;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.END_PORTAL_FACE}): 1.12.2 coremods answer which faces of an end portal are drawn (the end
 * gateway has its own method, as in 1.12). A no-op without such a hook.
 */
@CoremodHook
@Mixin(TheEndPortalBlockEntity.class)
public abstract class EndPortalFaceHookGame1122bMixin {
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodG2bEndPortalFace(Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesGame1122b.END_PORTAL_FACE.listed()) return;
        Boolean drawn = CoremodSitesGame1122b.endPortalFace(face);
        if (drawn != null) cir.setReturnValue(drawn);
    }
}

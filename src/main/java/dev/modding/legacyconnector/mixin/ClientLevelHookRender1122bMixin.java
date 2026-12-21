package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.ADD_ENTITY}): 1.12.2 coremods hooked {@code WorldClient.addEntityToWorld}, where the client
 * world takes in an entity the server spawned: true leaves it out. 1.21's {@code ClientLevel.addEntity} (the legacy shim's addEntityToWorld calls it). A
 * no-op without such a hook.
 */
@CoremodHook
@Mixin(ClientLevel.class)
public abstract class ClientLevelHookRender1122bMixin {
    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodAddEntity(int entityId, Entity entity, CallbackInfo ci) {
        if (CoremodSitesRender1122b.ADD_ENTITY.listed() && CoremodSitesRender1122b.addEntityCancelled((ClientLevel) (Object) this, entity)) ci.cancel();
    }
}

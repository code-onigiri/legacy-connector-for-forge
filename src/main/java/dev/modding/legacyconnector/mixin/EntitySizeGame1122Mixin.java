package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Entity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122.ENTITY_SIZE}): 1.12.2 coremods heard an entity's size set ({@code Entity.setSize}, the entity's own
 * width and height, for example to keep them while they scale it). The 1.21 game sets an entity's size in {@code refreshDimensions}; the hook hears the size
 * of the entity's pose without a living entity's scale. A no-op without such hooks.
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class EntitySizeGame1122Mixin {
    @Inject(method = "refreshDimensions", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodEntitySize(CallbackInfo ci) {
        if (CoremodSitesGame1122.ENTITY_SIZE.listed()) CoremodSitesGame1122.entitySize((Entity) (Object) this);
    }
}

package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.LIGHTNING_CREATED}): 1.7.10 coremods set up every lightning bolt in its constructor. Server levels only. A no-op without such hooks.
 */
@CoremodHook
@Mixin(LightningBolt.class)
public abstract class LightningCreatedHookMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodBolt(EntityType<? extends LightningBolt> type, Level level, CallbackInfo ci) {
        if (CoremodSitesWorld.LIGHTNING_CREATED.listed()) CoremodSitesWorld.lightningCreated((LightningBolt) (Object) this);
    }
}

package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.CREEPER_CREATED}): 1.7.10 coremods added AI tasks to every creeper in its constructor (the
 * tasks run as goals). Server levels only; a no-op without such hooks.
 */
@CoremodHook
@Mixin(Creeper.class)
public abstract class CreeperCreatedHookMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodCreated(EntityType<? extends Creeper> type, Level level, CallbackInfo ci) {
        if (CoremodSitesWorld.CREEPER_CREATED.listed()) CoremodSitesWorld.creeperCreated((Mob) (Object) this);
    }
}

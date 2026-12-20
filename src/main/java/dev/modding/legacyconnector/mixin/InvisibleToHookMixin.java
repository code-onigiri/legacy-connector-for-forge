package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.INVISIBLE_TO}): 1.7.10 coremods decided whether an entity is invisible to a given player. A no-op without such hooks.
 */
@CoremodHook
@Mixin(Entity.class)
public abstract class InvisibleToHookMixin {
    @WrapOperation(method = "isInvisibleTo", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isInvisible()Z"), require = 0)
    private boolean legacyconnector$coremodInvisible(Entity self, Operation<Boolean> original, Player player) {
        boolean invisible = original.call(self);
        return CoremodSitesWorld.INVISIBLE_TO.listed() ? CoremodSitesWorld.invisibleTo(self, player, invisible) : invisible;
    }
}

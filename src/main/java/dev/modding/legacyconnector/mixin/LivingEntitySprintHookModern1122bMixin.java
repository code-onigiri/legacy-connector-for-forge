package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.Client.SPRINT}): 1.12.2 coremods answer the sprinting value the local player sets
 * ({@code EntityPlayerSP.setSprinting}; 1.21's LocalPlayer has none of its own, so the place is {@code LivingEntity.setSprinting}, for the local player
 * only). Client only (the dist is checked before the client class is touched). A no-op without such a hook.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class LivingEntitySprintHookModern1122bMixin {
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true, require = 0)
    private boolean legacyconnector$coremodModernSprintSet(boolean sprinting) {
        if (!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient() || !CoremodSitesModern1122b.Client.SPRINT.listed()) return sprinting;
        return CoremodSitesModern1122b.Client.sprinting((LivingEntity) (Object) this, sprinting);
    }
}

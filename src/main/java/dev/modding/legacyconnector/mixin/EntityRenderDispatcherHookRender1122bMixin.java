package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.SHADOW_AND_FIRE}): 1.12.2 coremods put a hook first in {@code Render.doRenderShadowAndFire}
 * that answers false to leave an entity's shadow and flames out. 1.21's {@code EntityRenderDispatcher.render} draws both after the entity: the hook is
 * asked once (at the flames) and its answer kept for the shadow. A no-op without such a hook.
 */
@CoremodHook
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherHookRender1122bMixin {
    private static final String RENDER = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;displayFireAnimation()Z"), require = 0)
    private boolean legacyconnector$coremodShadowFireFlames(Entity entity, Operation<Boolean> original) {
        boolean flames = original.call(entity);
        if (!CoremodSitesRender1122b.SHADOW_AND_FIRE.listed()) return flames;
        return CoremodSitesRender1122b.shadowAndFire(entity, false) && flames;
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;renderShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/Entity;FFLnet/minecraft/world/level/LevelReader;F)V"),
            require = 0)
    private void legacyconnector$coremodShadowFireShadow(PoseStack pose, MultiBufferSource buffers, Entity entity, float weight, float partialTick, LevelReader level,
            float radius, Operation<Void> original) {
        if (CoremodSitesRender1122b.SHADOW_AND_FIRE.listed() && !CoremodSitesRender1122b.shadowAndFire(entity, true)) return;
        original.call(pose, buffers, entity, weight, partialTick, level, radius);
    }
}

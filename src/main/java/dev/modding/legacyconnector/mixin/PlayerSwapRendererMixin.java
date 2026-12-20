package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Class swap of a legacy coremod (see {@code PlayerSwapRuntime}): {@code EntityRenderer} (client): the light of a player model is the swapped class's
 * {@code getBrightnessForRender} (sky light {@code << 20 | block light << 4}, the packing the modern renderer takes too).
 */
@CoremodHook
@Mixin(net.minecraft.client.renderer.entity.EntityRenderer.class)
public abstract class PlayerSwapRendererMixin {
    @Inject(method = "getPackedLightCoords", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapPackedLight(net.minecraft.world.entity.Entity entity, float partialTicks, CallbackInfoReturnable<Integer> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(entity, SwapSlot.BRIGHTNESS)) return;
        Object result = PlayerSwapRuntime.call(entity, SwapSlot.BRIGHTNESS, partialTicks, null, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Integer) result);
    }
}

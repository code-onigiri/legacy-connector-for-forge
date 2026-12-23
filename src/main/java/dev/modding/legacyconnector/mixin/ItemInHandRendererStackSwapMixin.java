package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.util.HeldStackSwap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Leaves a held stack that was replaced by one of equal contents to the item's own {@code shouldCauseReequipAnimation}, for legacy items written when
 * that hook was asked about every replacement ({@link HeldStackSwap}). The renderer takes the new stack over right after, as the hook answers.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererStackSwapMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;matches(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"), require = 0)
    private boolean legacyconnector$askLegacyHookFirst(ItemStack shown, ItemStack held, Operation<Boolean> original) {
        return !HeldStackSwap.hookSeesSwap(shown, held) && original.call(shown, held);
    }
}

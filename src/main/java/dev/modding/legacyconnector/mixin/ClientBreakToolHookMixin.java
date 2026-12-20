package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of block breaking on the client (generic, {@link CoremodSitesClient#SAME_BREAKING_TOOL}): 1.7.10's
 * {@code PlayerControllerMP.sameToolAndBlock} compared the held stack with the stack breaking started with; a hook answers that comparison
 * (modern: {@code sameDestroyTarget}, the stack check {@code shouldCauseBlockBreakReset}). A no-op without such a hook.
 */
@CoremodHook
@Mixin(MultiPlayerGameMode.class)
public abstract class ClientBreakToolHookMixin {
    @WrapOperation(method = "sameDestroyTarget(Lnet/minecraft/core/BlockPos;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shouldCauseBlockBreakReset(Lnet/minecraft/world/item/ItemStack;)Z"), require = 0)
    private boolean legacyconnector$coremodSameBreakingTool(ItemStack breakingWith, ItemStack held, Operation<Boolean> original) {
        if (CoremodSitesClient.SAME_BREAKING_TOOL.listed()) {
            Boolean same = CoremodSitesClient.sameBreakingTool(held, breakingWith);
            if (same != null) return !same;
        }
        return original.call(breakingWith, held);
    }
}

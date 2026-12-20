package dev.modding.legacyconnector.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.SlabBlock;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.SLAB_USE}): 1.12.2 coremods refuse the use of a slab item on a block ({@code ItemSlab.onItemUse},
 * before it places or merges); 1.21's slab items are block items of a slab block. A no-op without such a hook.
 */
@CoremodHook
@Mixin(BlockItem.class)
public abstract class BlockItemSlabHookGame1122bMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodG2bSlabUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!CoremodSitesGame1122b.SLAB_USE.listed() || !(((BlockItem) (Object) this).getBlock() instanceof SlabBlock) || context.getItemInHand().isEmpty()) return;
        if (!CoremodSitesGame1122b.slabUseAllowed(context)) cir.setReturnValue(InteractionResult.FAIL);
    }
}

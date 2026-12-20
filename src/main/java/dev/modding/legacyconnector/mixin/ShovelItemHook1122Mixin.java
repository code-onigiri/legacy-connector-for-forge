package dev.modding.legacyconnector.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED}): 1.12.2 coremods keep a shovel from making a path at a position a hook protects. A no-op without such a hook.
 */
@CoremodHook
@Mixin(ShovelItem.class)
public abstract class ShovelItemHook1122Mixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodPathAllowed(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED.listed() && !CoremodSitesMore1122.blockChangeAllowed(context.getLevel(), context.getClickedPos())) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}

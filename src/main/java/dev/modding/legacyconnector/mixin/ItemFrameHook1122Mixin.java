package dev.modding.legacyconnector.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.ITEM_FRAME_USED}): 1.12.2 coremods call a hook first thing when a player uses an item frame. A no-op without such a hook.
 */
@CoremodHook
@Mixin(ItemFrame.class)
public abstract class ItemFrameHook1122Mixin {
    @Inject(method = "interact", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodItemFrameUsed(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (CoremodSitesMore1122.ITEM_FRAME_USED.listed()) CoremodSitesMore1122.itemFrameUsed(player, hand);
    }
}

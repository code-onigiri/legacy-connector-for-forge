package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122.ITEM_TOUCHED}): 1.12.2 coremods decide first whether a player touching an item entity picks
 * it up ({@code EntityItem.onCollideWithPlayer}, 1.21's {@code playerTouch}). A no-op without such a hook.
 */
@CoremodHook
@Mixin(ItemEntity.class)
public abstract class ItemEntityHookModern1122Mixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodModernItemTouched(Player player, CallbackInfo ci) {
        if (CoremodSitesModern1122.ITEM_TOUCHED.listed() && CoremodSitesModern1122.itemTouchCancelled((ItemEntity) (Object) this, player)) ci.cancel();
    }
}

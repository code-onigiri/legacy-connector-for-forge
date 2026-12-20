package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.ITEM_RAY_TRACE}): 1.12.2 coremods stand in for the block trace of {@code Item.rayTrace}
 * (buckets, bottles, lily pads...), 1.21's {@code Item.getPlayerPOVHitResult}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Item.class)
public abstract class ItemRayTraceHookGame1122bMixin {
    @Inject(method = "getPlayerPOVHitResult", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$coremodG2bItemRayTrace(Level level, Player player, ClipContext.Fluid fluid, CallbackInfoReturnable<BlockHitResult> cir) {
        if (!CoremodSitesGame1122b.ITEM_RAY_TRACE.listed()) return;
        BlockHitResult hit = CoremodSitesGame1122b.itemRayTrace(level, player, fluid);
        if (hit != null) cir.setReturnValue(hit);
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.BOAT_RAY_TRACE}): 1.12.2 coremods stand in for the boat item's own block trace. 1.12's boat
 * did not trace through {@code Item.rayTrace}, so the item trace's hooks are left out here. A no-op without such hooks.
 */
@CoremodHook
@Mixin(BoatItem.class)
public abstract class BoatItemHookGame1122bMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BoatItem;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/ClipContext$Fluid;)Lnet/minecraft/world/phys/BlockHitResult;"),
            require = 0)
    private BlockHitResult legacyconnector$coremodG2bBoatRayTrace(Level level, Player player, ClipContext.Fluid fluid, Operation<BlockHitResult> original) {
        if (CoremodSitesGame1122b.BOAT_RAY_TRACE.listed()) {
            BlockHitResult hit = CoremodSitesGame1122b.boatRayTrace(level, player);
            if (hit != null) return hit;
        }
        if (!CoremodSitesGame1122b.ITEM_RAY_TRACE.listed()) return original.call(level, player, fluid);
        CoremodSitesGame1122b.boatTrace(true);
        try {
            return original.call(level, player, fluid);
        } finally {
            CoremodSitesGame1122b.boatTrace(false);
        }
    }
}

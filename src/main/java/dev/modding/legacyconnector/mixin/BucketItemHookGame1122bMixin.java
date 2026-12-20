package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.BUCKET_SOLID}): 1.12.2 coremods answer whether the block a bucket empties into is solid
 * ({@code ItemBucket.tryPlaceContainedLiquid}); 1.21 asks {@code canBeReplaced(fluid)}, "replaceable or not solid". A no-op without such a hook.
 */
@CoremodHook
@Mixin(BucketItem.class)
public abstract class BucketItemHookGame1122bMixin {
    @WrapOperation(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;canBeReplaced(Lnet/minecraft/world/level/material/Fluid;)Z"),
            require = 0)
    private boolean legacyconnector$coremodG2bBucketSolid(BlockState state, Fluid fluid, Operation<Boolean> original) {
        boolean value = original.call(state, fluid);
        return CoremodSitesGame1122b.BUCKET_SOLID.listed() ? CoremodSitesGame1122b.bucketReplaces(state, value) : value;
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.BUCKET_PLACE}): 1.7.10 coremods set the liquid a bucket places themselves (or refused
 * it: buckets that do not work in some places). A no-op without such hooks.
 */
@CoremodHook
@Mixin(BucketItem.class)
public abstract class BucketPlaceHookMixin {
    @WrapOperation(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            require = 0)
    private boolean legacyconnector$coremodBucket(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (CoremodSitesWorld.BUCKET_PLACE.listed()) {
            Boolean placed = CoremodSitesWorld.bucketPlace(level, pos, state, flags);
            if (placed != null) return placed;
        }
        return original.call(level, pos, state, flags);
    }
}

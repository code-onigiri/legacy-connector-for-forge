package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.block.state.BlockBehaviour;
import dev.modding.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Entity movement skips the blocks on the edge of its search area unless the state's cached shape is "large" (reaches outside the cell, like a fence).
 * The cache is built without a world, where a legacy block that computes its collision box per position answers a plain cube, so a post 1.5 high
 * was ignored once the player stood on it (no bounding box). Such blocks always count as large; their real shape is still asked per position.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class LargeCollisionShapeHookMixin {
    @Inject(method = "hasLargeCollisionShape()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$largeCollision(CallbackInfoReturnable<Boolean> cir) {
        if (((BlockBehaviour.BlockStateBase) (Object) this).getBlock() instanceof LegacyBlockAdapter a && a.mayCollideBeyondCell()) cir.setReturnValue(true);
    }
}

package dev.modding.legacyconnector.mixin;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED}): 1.12.2 coremods keep a grazing mob from eating grass at a position a hook protects. A no-op without such a hook.
 */
@CoremodHook
@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalHook1122Mixin {
    @Shadow @Final private static Predicate<BlockState> IS_TALL_GRASS;
    @Shadow @Final private Mob mob;
    @Shadow @Final private Level level;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodEatAllowed(CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesMore1122.BLOCK_CHANGE_ALLOWED.listed() || !cir.getReturnValueZ()) return;
        BlockPos pos = mob.blockPosition();
        BlockPos eaten = IS_TALL_GRASS.test(level.getBlockState(pos)) ? pos : pos.below(); // the block the goal eats: the grass plant, else the grass block below
        if (!CoremodSitesMore1122.blockChangeAllowed(level, eaten)) cir.setReturnValue(false);
    }
}

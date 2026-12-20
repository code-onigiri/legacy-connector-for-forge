package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook sites (generic, {@code CoremodSites1122.SLIPPERINESS}, {@code SLIPPERINESS_RAW}): 1.12.2 coremods put a hook on the ground friction of
 * {@code EntityLivingBase.travel} (slipperiness times 0.91, or Forge's getSlipperiness itself), receiving the entity and the block below. A no-op without such a hook.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class LivingEntitySlipperinessHookMixin {
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFriction(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;)F"),
            require = 0)
    private float legacyconnector$coremodSlipperiness(BlockState ground, LevelReader level, BlockPos pos, Entity entity, Operation<Float> original) {
        float friction = original.call(ground, level, pos, entity);
        // the hooks right after Forge's getSlipperiness come first, then the ones after its multiplication by 0.91
        if (CoremodSites1122.SLIPPERINESS_RAW.listed()) friction = CoremodSites1122.slipperinessRaw((LivingEntity) (Object) this, ground, friction);
        return CoremodSites1122.SLIPPERINESS.listed() ? CoremodSites1122.slipperiness((LivingEntity) (Object) this, ground, friction) : friction;
    }
}

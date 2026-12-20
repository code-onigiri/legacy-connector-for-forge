package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Predicate;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.TEMPTS}): 1.12.2 coremods answer whether a held stack tempts an animal last thing in {@code EntityAITempt.isTempting}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(TemptGoal.class)
public abstract class TemptGoalHook1122Mixin {
    @SuppressWarnings({"rawtypes", "unchecked"})
    @WrapOperation(method = "shouldFollow", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"), require = 0)
    private boolean legacyconnector$coremodTempts(Predicate items, Object stack, Operation<Boolean> original) {
        boolean value = original.call(items, stack);
        return CoremodSitesMore1122.TEMPTS.listed() && stack instanceof ItemStack s ? CoremodSitesMore1122.tempts(value, s) : value;
    }
}

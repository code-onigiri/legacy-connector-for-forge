package dev.modding.legacyconnector.mixin;

import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.ModLoadedCondition;
import dev.modding.legacyconnector.core.LegacyMods;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A modern data condition {@code forge:mod_loaded <id>} asks for the modern mod of that id. A legacy mod run through a shim (1.7.10,
 * 1.12.2 and the like) that holds the id is not it. A modern mod id that {@code core/ModernNames} serves does count.
 */
@Mixin(value = ModLoadedCondition.class, remap = false)
public abstract class ModLoadedConditionLegacyMixin {
    @Shadow @Final private String modid;

    @Inject(method = "test(Lnet/minecraftforge/common/crafting/conditions/ICondition$IContext;)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$shimHostedIsNotModern(ICondition.IContext context, CallbackInfoReturnable<Boolean> cir) {
        String id = this.modid;
        if (dev.modding.legacyconnector.core.ModernNames.serves(id)) cir.setReturnValue(true);
        else if (LegacyMods.shimHostedId(id)) cir.setReturnValue(false);
    }
}

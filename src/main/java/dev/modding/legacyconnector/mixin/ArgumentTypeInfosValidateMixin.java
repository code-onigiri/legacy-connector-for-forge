package dev.modding.legacyconnector.mixin;

import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import dev.modding.legacyconnector.core.CommandArgumentValidation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See {@link CommandArgumentValidation}: during {@code Commands.validate()} a mod's own argument type counts as registered. */
@Mixin(ArgumentTypeInfos.class)
public abstract class ArgumentTypeInfosValidateMixin {
    @Inject(method = "isClassRecognized", at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$lenientDuringValidate(Class<?> clazz, CallbackInfoReturnable<Boolean> cir) {
        if (CommandArgumentValidation.inValidate && CommandArgumentValidation.deferredToModLoading(clazz)) cir.setReturnValue(true);
    }
}

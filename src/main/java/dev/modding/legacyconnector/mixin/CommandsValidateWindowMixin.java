package dev.modding.legacyconnector.mixin;

import net.minecraft.commands.Commands;
import dev.modding.legacyconnector.core.CommandArgumentValidation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the window of {@code Commands.validate()} (the dedicated server's bootstrap check); see {@link CommandArgumentValidation}. */
@Mixin(Commands.class)
public abstract class CommandsValidateWindowMixin {
    @Inject(method = "validate", at = @At("HEAD"), require = 0)
    private static void legacyconnector$validateStart(CallbackInfo ci) {
        CommandArgumentValidation.inValidate = true;
    }

    @Inject(method = "validate", at = @At("RETURN"), require = 0)
    private static void legacyconnector$validateEnd(CallbackInfo ci) {
        CommandArgumentValidation.inValidate = false;
    }
}

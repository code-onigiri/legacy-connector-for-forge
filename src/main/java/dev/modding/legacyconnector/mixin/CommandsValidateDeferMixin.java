package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.Bootstrap;
import net.minecraftforge.fml.ModList;
import dev.modding.legacyconnector.core.DeferredCommandsValidation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Development runs only: vanilla calls {@code Commands.validate()} from {@code Bootstrap.validate()} when {@code SharedConstants.IS_RUNNING_IN_IDE}
 * is set, and NeoForge 1.21.1 reaches that before any mod is loaded. A mod whose mixin adds commands to the {@code Commands} constructor (the usual
 * way of mods built for several loaders) then has its custom argument types checked before its registrations ran, and the game stops with
 * "Unregistered argument types" although it would run (Forge 1.20.1 loaded mods first; a production game never runs this check). Before mod
 * loading the check is moved to server start (DeferredCommandsValidation), where it runs once and reports instead of stopping the game.
 */
@Mixin(Bootstrap.class)
public abstract class CommandsValidateDeferMixin {
    @WrapOperation(method = "validate", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/Commands;validate()V"), require = 0)
    private static void legacyconnector$deferCommandsValidation(Operation<Void> original) {
        if (ModList.get() == null) {
            DeferredCommandsValidation.defer();
            return;
        }
        original.call();
    }
}

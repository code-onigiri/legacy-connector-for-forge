package dev.modding.legacyconnector.mixin;

import java.util.function.Supplier;
import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows reading a config value whose file is not loaded yet by returning its default without caching.
 */
@Mixin(value = ForgeConfigSpec.ConfigValue.class, remap = false)
public abstract class ConfigValueUnloadedMixin<T> {
    @Shadow
    private Supplier<T> defaultSupplier;

    @Shadow
    private ForgeConfigSpec spec;

    @Inject(method = "get()Ljava/lang/Object;", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void legacyconnector$unloadedDefault(CallbackInfoReturnable<T> cir) {
        if (spec != null && !spec.isLoaded()) cir.setReturnValue(defaultSupplier.get());
    }
}

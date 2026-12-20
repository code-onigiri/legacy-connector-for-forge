package dev.modding.legacyconnector.mixin;

import net.minecraft.server.Main;
import dev.modding.legacyconnector.core.ServerStartGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the start failures {@code Main.main} logs before it returns, and ends the process when {@code main} returns after one
 * ({@link ServerStartGuard}). The other early returns of {@code main} (EULA, {@code --initSettings}, {@code --help}, ...) are not marked.
 */
@Mixin(Main.class)
public abstract class ServerMainFailedStartMixin {
    @Inject(method = "main", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Throwable;)V", remap = false), require = 0)
    private static void legacyconnector$dataPacksFailed(String[] args, CallbackInfo ci) {
        ServerStartGuard.failureLogged("the data packs did not load");
    }

    @Inject(method = "main", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;error(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V", remap = false), require = 0)
    private static void legacyconnector$worldDataFailed(String[] args, CallbackInfo ci) {
        ServerStartGuard.failureLogged("the world data could not be read");
    }

    @Inject(method = "main", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;error(Lorg/slf4j/Marker;Ljava/lang/String;Ljava/lang/Throwable;)V", remap = false), require = 0)
    private static void legacyconnector$startFailed(String[] args, CallbackInfo ci) {
        ServerStartGuard.failureLogged("an exception while the server was created");
    }

    @Inject(method = "main", at = @At("RETURN"))
    private static void legacyconnector$exitOnFailedStart(String[] args, CallbackInfo ci) {
        ServerStartGuard.mainReturned();
    }
}

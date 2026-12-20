package dev.modding.legacyconnector.mixin;

import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import dev.modding.legacyconnector.core.ServerStartGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records that a server thread was started ({@link ServerStartGuard}): a {@code main} that returns after this started a server. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerSpinMixin {
    @Inject(method = "spin", at = @At("HEAD"))
    private static <S extends MinecraftServer> void legacyconnector$spinning(Function<Thread, S> factory, CallbackInfoReturnable<S> cir) {
        ServerStartGuard.spinning();
    }
}

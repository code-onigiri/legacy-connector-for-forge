package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesServer.SERVER_TICK}): 1.7.10 coremods replaced the {@code tick()} call of {@code MinecraftServer.run}.
 * Its place is the {@code tickServer} call of {@code runServer}: the hook runs the tick through the server's {@code tick()}, or pauses it (the tick
 * manager is frozen). A no-op without such a hook.
 */
@CoremodHook
@Mixin(MinecraftServer.class)
public abstract class ServerTickHookMixin {
    @WrapOperation(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"),
            require = 0)
    private void legacyconnector$coremodServerTick(MinecraftServer server, BooleanSupplier hasTime, Operation<Void> original) {
        if (!CoremodSitesServer.SERVER_TICK.listed()) {
            original.call(server, hasTime);
            return;
        }
        CoremodSitesServer.tickServer(server, hasTime, s -> original.call(server, s));
    }
}

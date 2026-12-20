package dev.modding.legacyconnector.mixin;

import net.minecraft.util.HttpUtil;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.LAN_PORT}): 1.12.2 coremods answer the port a LAN server tries (0: any free port), the port the
 * probe socket of {@code HttpUtil.getAvailablePort} binds. A no-op without such a hook.
 */
@CoremodHook
@Mixin(HttpUtil.class)
public abstract class HttpUtilHookGame1122bMixin {
    @ModifyArg(method = "getAvailablePort", at = @At(value = "INVOKE", target = "Ljava/net/ServerSocket;<init>(I)V"), index = 0, require = 0)
    private static int legacyconnector$coremodG2bLanPort(int port) {
        return CoremodSitesGame1122b.LAN_PORT.listed() ? CoremodSitesGame1122b.lanPort(port) : port;
    }
}

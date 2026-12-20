package dev.modding.legacyconnector.mixin;

import net.minecraft.util.profiling.ActiveProfiler;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site of 1.7.10's {@code Profiler.startSection} (generic, {@link CoremodSitesClientGui#PROFILE}): every section a profiler opens, also
 * with profiling off (1.7.10 ran the hook before its own "enabled" check); only names with a 1.7.10 counterpart reach a hook (one map look-up, no
 * allocation for the others). No-op without such hooks.
 * The recording profiler: its popPush, push(Supplier) and startTick ("root") all go through push(String).
 */
@CoremodHook
@Mixin(ActiveProfiler.class)
public abstract class ClientGuiProfilerHookMixin {
    @Inject(method = "push(Ljava/lang/String;)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodProfileSection(String name, CallbackInfo ci) {
        if (CoremodSitesClientGui.PROFILE.listed()) CoremodSitesClientGui.section(name);
    }
}

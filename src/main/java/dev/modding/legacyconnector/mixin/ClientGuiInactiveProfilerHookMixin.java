package dev.modding.legacyconnector.mixin;

import net.minecraft.util.profiling.InactiveProfiler;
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
 * The profiler the game uses while nothing records (its methods do nothing). push(Supplier) is left alone: its names are computed (registry ids)
 * and none has a 1.7.10 counterpart, so asking the supplier would only cost.
 */
@CoremodHook
@Mixin(InactiveProfiler.class)
public abstract class ClientGuiInactiveProfilerHookMixin {
    @Inject(method = "push(Ljava/lang/String;)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodProfileSectionIdle(String name, CallbackInfo ci) {
        if (CoremodSitesClientGui.PROFILE.listed()) CoremodSitesClientGui.section(name);
    }

    @Inject(method = "popPush(Ljava/lang/String;)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodProfileSectionIdleSwap(String name, CallbackInfo ci) {
        if (CoremodSitesClientGui.PROFILE.listed()) CoremodSitesClientGui.section(name);
    }

    /** The recording profiler opens "root" at each tick start; 1.7.10's game loop did so itself. */
    @Inject(method = "startTick()V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodProfileRootIdle(CallbackInfo ci) {
        if (CoremodSitesClientGui.PROFILE.listed()) CoremodSitesClientGui.section("root");
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site of 1.7.10's {@code Profiler.startSection} (generic, {@link CoremodSitesClientGui#PROFILE}): every section a profiler opens, also
 * with profiling off (1.7.10 ran the hook before its own "enabled" check); only names with a 1.7.10 counterpart reach a hook (one map look-up, no
 * allocation for the others). No-op without such hooks.
 * The combined profiler of {@code ProfilerFiller.tee} (pie chart and recording at once): it pushes to both halves, so the hook runs once here and
 * not again in the halves.
 */
@CoremodHook
@Mixin(targets = "net.minecraft.util.profiling.ProfilerFiller$1")
public abstract class ClientGuiTeeProfilerHookMixin {
    @WrapMethod(method = "push(Ljava/lang/String;)V", require = 0)
    private void legacyconnector$coremodProfileSectionTee(String name, Operation<Void> original) {
        if (!CoremodSitesClientGui.PROFILE.listed()) original.call(name);
        else CoremodSitesClientGui.teeSection(name, () -> original.call(name));
    }

    @WrapMethod(method = "popPush(Ljava/lang/String;)V", require = 0)
    private void legacyconnector$coremodProfileSectionTeeSwap(String name, Operation<Void> original) {
        if (!CoremodSitesClientGui.PROFILE.listed()) original.call(name);
        else CoremodSitesClientGui.teeSection(name, () -> original.call(name));
    }

    @WrapMethod(method = "startTick()V", require = 0)
    private void legacyconnector$coremodProfileRootTee(Operation<Void> original) {
        if (!CoremodSitesClientGui.PROFILE.listed()) original.call();
        else CoremodSitesClientGui.teeSection("root", () -> original.call());
    }
}

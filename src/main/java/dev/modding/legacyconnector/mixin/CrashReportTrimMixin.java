package dev.modding.legacyconnector.mixin;

import net.minecraft.CrashReport;
import dev.modding.legacyconnector.core.report.StackTrim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every crash report folds the repeating part of its exception's stack trace ({@link StackTrim}), so a stack overflow's report stays small. */
@Mixin(CrashReport.class)
public abstract class CrashReportTrimMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void legacyconnector$foldLoops(String title, Throwable exception, CallbackInfo ci) {
        StackTrim.trim(exception);
    }
}

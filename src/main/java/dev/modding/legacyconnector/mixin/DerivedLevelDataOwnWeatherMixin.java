package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.storage.DerivedLevelData;
import dev.modding.legacyconnector.core.DimensionWeather;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A legacy mod dimension's weather of its own ({@link DimensionWeather}): once one is attached, the derived level data answers with
 * and stores its rain and thunder state instead of reading the overworld's and dropping writes. Without one, vanilla's behavior.
 */
@Mixin(DerivedLevelData.class)
public abstract class DerivedLevelDataOwnWeatherMixin implements DimensionWeather.Holder {
    @Unique
    private volatile DimensionWeather legacyconnector$weather;

    @Override
    public DimensionWeather legacyconnector$ownWeather() {
        return legacyconnector$weather;
    }

    @Override
    public void legacyconnector$setOwnWeather(DimensionWeather weather) {
        legacyconnector$weather = weather;
    }

    @Inject(method = "isRaining", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$isRaining(CallbackInfoReturnable<Boolean> cir) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null) cir.setReturnValue(w.raining);
    }

    @Inject(method = "isThundering", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$isThundering(CallbackInfoReturnable<Boolean> cir) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null) cir.setReturnValue(w.thundering);
    }

    @Inject(method = "getRainTime", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$getRainTime(CallbackInfoReturnable<Integer> cir) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null) cir.setReturnValue(w.rainTime);
    }

    @Inject(method = "getThunderTime", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$getThunderTime(CallbackInfoReturnable<Integer> cir) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null) cir.setReturnValue(w.thunderTime);
    }

    @Inject(method = "getClearWeatherTime", at = @At("HEAD"), cancellable = true)
    private void legacyconnector$getClearWeatherTime(CallbackInfoReturnable<Integer> cir) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null) cir.setReturnValue(w.clearWeatherTime);
    }

    @Inject(method = "setRaining", at = @At("HEAD"))
    private void legacyconnector$setRaining(boolean raining, CallbackInfo ci) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null && w.raining != raining) {
            w.raining = raining;
            w.setDirty();
        }
    }

    @Inject(method = "setThundering", at = @At("HEAD"))
    private void legacyconnector$setThundering(boolean thundering, CallbackInfo ci) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null && w.thundering != thundering) {
            w.thundering = thundering;
            w.setDirty();
        }
    }

    @Inject(method = "setRainTime", at = @At("HEAD"))
    private void legacyconnector$setRainTime(int time, CallbackInfo ci) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null && w.rainTime != time) {
            w.rainTime = time;
            w.setDirty();
        }
    }

    @Inject(method = "setThunderTime", at = @At("HEAD"))
    private void legacyconnector$setThunderTime(int time, CallbackInfo ci) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null && w.thunderTime != time) {
            w.thunderTime = time;
            w.setDirty();
        }
    }

    @Inject(method = "setClearWeatherTime", at = @At("HEAD"))
    private void legacyconnector$setClearWeatherTime(int time, CallbackInfo ci) {
        DimensionWeather w = legacyconnector$weather;
        if (w != null && w.clearWeatherTime != time) {
            w.clearWeatherTime = time;
            w.setDirty();
        }
    }
}

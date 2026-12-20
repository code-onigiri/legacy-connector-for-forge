package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesFood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesFood}): a 1.7.10 coremod that reworks hunger rewrites FoodStats.onUpdate around its hooks (ALLOW/DENY in
 * front of the vanilla conditions, deltas read off the hooks' answers, a starvation timer of its own). While such a hook is listed the tick here is that
 * patched one ({@code CoremodSitesFood.run}); without one it is the game's.
 */
@CoremodHook
@Mixin(FoodData.class)
public abstract class FoodDataTickHook1710Mixin implements CoremodSitesFood.Food {
    @Shadow
    private int foodLevel;
    @Shadow
    private float saturationLevel;
    @Shadow
    private float exhaustionLevel;
    @Shadow
    private int tickTimer;
    @Shadow
    private int lastFoodLevel;

    @Shadow
    public abstract void addExhaustion(float exhaustion);

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodFoodTick(Player player, CallbackInfo ci) {
        if (CoremodSitesFood.TICK_LISTED && CoremodSitesFood.tick(this, player)) ci.cancel();
    }

    @Override
    public int lc$food() {
        return foodLevel;
    }

    @Override
    public void lc$food(int value) {
        foodLevel = value;
    }

    @Override
    public float lc$saturation() {
        return saturationLevel;
    }

    @Override
    public void lc$saturation(float value) {
        saturationLevel = value;
    }

    @Override
    public float lc$exhaustion() {
        return exhaustionLevel;
    }

    @Override
    public void lc$exhaustion(float value) {
        exhaustionLevel = value;
    }

    @Override
    public int lc$timer() {
        return tickTimer;
    }

    @Override
    public void lc$timer(int value) {
        tickTimer = value;
    }

    @Override
    public void lc$lastFood(int value) {
        lastFoodLevel = value;
    }

    @Override
    public void lc$addExhaustion(float value) {
        addExhaustion(value);
    }
}

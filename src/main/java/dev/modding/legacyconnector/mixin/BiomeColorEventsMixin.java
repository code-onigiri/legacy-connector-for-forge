package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.biome.Biome;
import dev.modding.legacyconnector.core.worldgen.LegacyBiomeColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The biome's grass, foliage and water colour after the legacy {@code BiomeEvent} colour listeners ({@link LegacyBiomeColors}). Every tint path
 * (vanilla's colour resolvers, Sodium's) asks these three methods. A no-op while no legacy mod listens.
 */
@Mixin(Biome.class)
public abstract class BiomeColorEventsMixin {
    @Inject(method = "getGrassColor(DD)I", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$grassColor(double x, double z, CallbackInfoReturnable<Integer> cir) {
        if (LegacyBiomeColors.listened(LegacyBiomeColors.Kind.GRASS)) legacyconnector$ask(LegacyBiomeColors.Kind.GRASS, cir);
    }

    @Inject(method = "getFoliageColor()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$foliageColor(CallbackInfoReturnable<Integer> cir) {
        if (LegacyBiomeColors.listened(LegacyBiomeColors.Kind.FOLIAGE)) legacyconnector$ask(LegacyBiomeColors.Kind.FOLIAGE, cir);
    }

    @Inject(method = "getWaterColor()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$waterColor(CallbackInfoReturnable<Integer> cir) {
        if (LegacyBiomeColors.listened(LegacyBiomeColors.Kind.WATER)) legacyconnector$ask(LegacyBiomeColors.Kind.WATER, cir);
    }

    private void legacyconnector$ask(LegacyBiomeColors.Kind kind, CallbackInfoReturnable<Integer> cir) {
        int color = cir.getReturnValueI();
        int answer = LegacyBiomeColors.color(kind, (Biome) (Object) this, color);
        if (answer != color) cir.setReturnValue(answer);
    }
}

package dev.modding.legacyconnector.mixin;

import com.mojang.serialization.Dynamic;
import dev.modding.legacyconnector.core.SavedDimensions;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A world opens although a legacy mod's dimension it lists is gone ({@link SavedDimensions}). */
@Mixin(LevelStorageSource.class)
public abstract class SavedDimensionsMixin {
    @ModifyArg(method = "readWorldGenSettings", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/Dynamic;)Lcom/mojang/serialization/DataResult;"))
    private static Dynamic<?> legacyconnector$withoutMissing(Dynamic<?> settings) {
        return SavedDimensions.withoutMissing(settings);
    }
}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.modding.legacyconnector.v1_12_2.dimension.DimensionTime1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A 1.7.10 or 1.12.2 dimension's provider, or a 1.14 or 1.15 {@code Dimension}, says in which chunks lightning strikes and snow and ice form ({@code canDoLightning}, {@code canDoRainSnowIce}). */
@Mixin(ServerLevel.class)
public abstract class ServerLevelChunkWeather1122Mixin {
    @ModifyExpressionValue(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"), require = 0)
    private boolean legacyconnector$providerLightning(boolean thundering, @Local(argsOnly = true) LevelChunk chunk) {
        ServerLevel level = (ServerLevel) (Object) this;
        return thundering && dev.modding.legacyconnector.v1_7_10.dimension.DimensionTime1710.lightning(level, chunk.getPos().x, chunk.getPos().z)
                && DimensionTime1122.lightning(level, chunk.getPos().x, chunk.getPos().z);
    }

}

package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import dev.modding.legacyconnector.v1_12_2.bridge.LegacySpawn1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** How far from the spawn point players appear in an overworld of a 1.7.10 or 1.12.2 world type ({@code WorldType.getSpawnFuzz}; a skyblock wants its island). */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSpawnFuzzLegacyMixin {
    @ModifyExpressionValue(method = "fudgeSpawnLocation", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getSpawnRadius(Lnet/minecraft/server/level/ServerLevel;)I"), require = 0)
    private int legacyconnector$typeSpawnFuzz(int radius, @Local(argsOnly = true) ServerLevel level) {
        return LegacySpawn1122.radius(level, radius);
    }
}

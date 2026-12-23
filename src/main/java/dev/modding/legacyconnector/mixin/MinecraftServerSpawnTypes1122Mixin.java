package dev.modding.legacyconnector.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import dev.modding.legacyconnector.v1_12_2.dimension.DimensionTime1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A 1.7.10 or 1.12.2 dimension's provider decides which mobs may spawn there, after the server set it for every level (start, change of difficulty). */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerSpawnTypes1122Mixin {
    @Inject(method = "updateMobSpawningFlags", at = @At("RETURN"), require = 0)
    private void legacyconnector$providerSpawnTypes(CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        for (ServerLevel level : server.getAllLevels()) {
            dev.modding.legacyconnector.v1_7_10.dimension.DimensionTime1710.spawnTypes(level, server.isSpawningMonsters(), server.isSpawningAnimals());
            DimensionTime1122.spawnTypes(level, server.isSpawningMonsters(), server.isSpawningAnimals());
        }
    }
}

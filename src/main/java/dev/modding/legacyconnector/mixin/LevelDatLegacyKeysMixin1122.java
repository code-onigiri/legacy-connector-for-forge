package dev.modding.legacyconnector.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.LevelStorageSource;
import dev.modding.legacyconnector.v1_12_2.bridge.GeneratorOptions1122;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.12 mods read the generator settings from level.dat itself; the keys are added as the file is written. Inert without 1.12.2 mods. */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
public abstract class LevelDatLegacyKeysMixin1122 {
    @Shadow @Final LevelStorageSource.LevelDirectory levelDirectory;

    @Inject(method = "saveDataTag(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/storage/WorldData;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("HEAD"), require = 0)
    private void legacyconnector$legacyLevelKeys(net.minecraft.core.RegistryAccess access, net.minecraft.world.level.storage.WorldData data,
            CompoundTag tag, CallbackInfo ci) {
        if (tag != null) GeneratorOptions1122.onSaveLevelData(this.levelDirectory.path(), tag);
    }
}

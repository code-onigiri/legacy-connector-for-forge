package dev.modding.legacyconnector.mixin;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The chunk Forge is posting {@code ChunkEvent.Load} for, null at any other time (a field Forge adds, so it has no obfuscated name). */
@Mixin(ChunkHolder.class)
public interface ChunkHolderLoadingAccess {
    @Accessor(value = "currentlyLoading", remap = false)
    LevelChunk legacyconnector$currentlyLoading();
}

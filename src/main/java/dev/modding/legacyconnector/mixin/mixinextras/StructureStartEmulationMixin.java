package dev.modding.legacyconnector.mixin.mixinextras;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.util.RandomSource;
import dev.modding.legacyconnector.core.emulation.LegacyEmulation;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy emulation: what structures place is never changed (ancient cities keep their deepslate, trial chambers their tuff and copper). */
@Mixin(StructureStart.class)
public abstract class StructureStartEmulationMixin {
    @WrapMethod(method = "placeInChunk")
    private void legacyconnector$markStructure(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
            BoundingBox box, ChunkPos chunk, Operation<Void> original) {
        if (!LegacyEmulation.WORLDGEN) {
            original.call(level, structures, generator, random, box, chunk);
            return;
        }
        LegacyEmulation.enterStructure();
        try {
            original.call(level, structures, generator, random, box, chunk);
        } finally {
            LegacyEmulation.exitStructure();
        }
    }
}

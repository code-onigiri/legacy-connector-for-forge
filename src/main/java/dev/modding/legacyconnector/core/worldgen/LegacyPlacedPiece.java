package dev.modding.legacyconnector.core.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The piece {@code /place structure} gets for a legacy structure class ({@link LegacyStructureClasses}): placing it builds the class once,
 * the way its mod's generator does, where the command stands. Its box is that chunk; the class builds as far as it reaches (the command
 * places into the live level). Never saved with a chunk (the command places a start without recording it; saved, it reads back as a
 * {@link LegacyMarkerPiece}, its type).
 */
final class LegacyPlacedPiece extends StructurePiece {
    private final String className;
    private final BlockPos at;
    private final long seed;
    private boolean built;

    LegacyPlacedPiece(String className, BlockPos at, long seed) {
        super(LegacyMarkerPiece.TYPE, 0, new BoundingBox(at.getX() & ~15, at.getY(), at.getZ() & ~15, (at.getX() & ~15) + 15, at.getY(), (at.getZ() & ~15) + 15));
        this.className = className;
        this.at = at;
        this.seed = seed;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, net.minecraft.nbt.CompoundTag tag) {
        // a marker once saved: the build is in the world already
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
            ChunkPos chunkPos, BlockPos pos) {
        if (built) return;
        built = true;
        LegacyStructureClasses.place(level, className, at, seed);
    }
}

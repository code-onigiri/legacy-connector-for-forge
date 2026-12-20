package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.HashMap;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.ChunkStatus;

/** Explicit opt-in integration fixture. It only changes detached proto chunks, never the level's chunks. */
public final class ShiftedChunkViewSelfTest1122 {
    private ShiftedChunkViewSelfTest1122() {}

    private static void require(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException(detail);
    }

    /** Invoke on a disposable server: {@code ShiftedChunkViewSelfTest1122.run(server.overworld())}. */
    public static String run(ServerLevel level) {
        if (level.getMinBuildHeight() > -64) throw new IllegalArgumentException("fixture requires build height -64");
        int cx = 40_000, cz = 40_000;
        var chunks = new HashMap<ChunkPos, ProtoChunk>();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var list = new ArrayList<ChunkAccess>();
        int radius = 4;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                var pos = new ChunkPos(cx + dx, cz + dz);
                var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level, biomes, null);
                chunk.setStatus(ChunkStatus.CARVERS);
                chunks.put(pos, chunk);
                list.add(chunk);
            }
        }
        var region = new WorldGenRegion(level, list, ChunkStatus.FEATURES, 1);
        var world = WorldBridge1122.wrap(region);
        var center = chunks.get(new ChunkPos(cx, cz));
        var neighbor = chunks.get(new ChunkPos(cx + 1, cz));
        var outside = chunks.get(new ChunkPos(cx + 2, cz));
        var shifted = new BlockPos((cx << 4) + 1, -24, (cz << 4) + 1);
        var outsideShifted = new BlockPos(((cx + 2) << 4) + 1, -24, (cz << 4) + 1);
        var neighborShifted = new BlockPos(((cx + 1) << 4) + 1, -24, (cz << 4) + 1);
        var normal = new BlockPos((cx << 4) + 2, 40, (cz << 4) + 2);
        center.setBlockState(shifted, Blocks.DEEPSLATE.defaultBlockState(), false);
        center.setBlockState(normal, Blocks.STONE.defaultBlockState(), false);
        outside.setBlockState(outsideShifted, Blocks.DEEPSLATE.defaultBlockState(), false);
        neighbor.setBlockState(neighborShifted, Blocks.DEEPSLATE.defaultBlockState(), false);
        var view = Chunk.mcc$of(world, center);
        var neighborView = Chunk.mcc$of(world, neighbor);
        var outsideView = Chunk.mcc$of(world, outside);
        var ore = legacyconnector.v1_12_2.net.minecraft.init.Blocks.DIAMOND_ORE.getDefaultState();
        var air = legacyconnector.v1_12_2.net.minecraft.init.Blocks.AIR.getDefaultState();
        var shiftedLegacy = new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(1, 40, 1);
        var normalLegacy = new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(2, 40, 2);
        try {
            World.mcc$enterShifted(-64);
            var read = view.getBlockState(shiftedLegacy);
            require(StatesBridge1122.toModern(read).is(Blocks.STONE),
                    "chunk reads shifted deepslate as legacy stone: actual=" + read + " raw=" + center.getBlockState(shifted));
            require(view.setBlockState(shiftedLegacy, air) == null && center.getBlockState(shifted).is(Blocks.DEEPSLATE),
                    "shifted pass refuses non-ore write");
            require(view.setBlockState(shiftedLegacy, ore) != null && center.getBlockState(shifted).is(Blocks.DEEPSLATE_DIAMOND_ORE),
                    "shifted pass accepts ore at shifted position and converts its deepslate variant");
            require(neighborView.setBlockState(shiftedLegacy, ore) != null && neighbor.getBlockState(neighborShifted).is(Blocks.DEEPSLATE_DIAMOND_ORE),
                    "shifted ore is placed across the center chunk boundary");
            require(dev.modding.legacyconnector.v1_7_10.bridge.DeferredGenWrites.pendingState(level, outsideShifted) == null,
                    "fixture starts without a deferred outside write");
            require(outsideView.setBlockState(shiftedLegacy, ore) == null && outside.getBlockState(outsideShifted).is(Blocks.DEEPSLATE),
                    "out-of-region shifted write is not applied");
            require(dev.modding.legacyconnector.v1_7_10.bridge.DeferredGenWrites.pendingState(level, outsideShifted) == null,
                    "out-of-region shifted write is not deferred");
            World.mcc$leaveShifted();
            World.mcc$setRefuseOres(true);
            require(view.setBlockState(normalLegacy, ore) == null && center.getBlockState(normal).is(Blocks.STONE),
                    "normal pass refuses ore write");
            require(view.setBlockState(normalLegacy, air) != null && center.getBlockState(normal).isAir(),
                    "normal pass retains non-ore write");
        } finally {
            World.mcc$leaveShifted();
            World.mcc$setRefuseOres(false);
            WorldBridge1122.mcc$releaseRegion();
        }
        return "passed: shifted reads and writes, ore partition, deepslate variant, and outside-region write";
    }
}

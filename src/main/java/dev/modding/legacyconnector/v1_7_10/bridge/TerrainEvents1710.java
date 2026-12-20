package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.ChunkProviderEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.ChunkProviderEvent.ReplaceBiomeBlocks;
import legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraft.world.level.WorldGenLevel;

/**
 * The terrain events 1.7.10 posted while it populated a chunk of the overworld, the Nether and the End: populate Pre, the
 * biome decorator's decorate Pre, ore Pre and Post (around vanilla's ores), decorate Post, populate Post. The modern
 * generator makes the vanilla features, so only the events are posted; mods generate from them (BuildCraft's oil and
 * NetherOres from populate, Railcraft's and Fisk's ores from ore Post). Chunks of legacy biomes get the decorate and ore
 * events from their own legacy decorator instead, and mod dimensions from their own chunk provider.
 */
public final class TerrainEvents1710 {

    /** Key of the generation turn (the arriving player's chunks first): GenerationTurns.turn. */
    private static final Object LOCK = new Object();

    private TerrainEvents1710() {}

    /**
     * Runs a legacy chunk event post with each handler under its mod's lock, the one that mod's world generators hold: 1.12.2/1.7.10 posted
     * chunk load/unload/populate events and ran generators on the one server thread, so mods keep plain (unsynchronised) sets and fields
     * shared between them, while here generation runs on the worldgen thread.
     */
    static void exclusive(Runnable post) {
        dev.modding.legacyconnector.core.event.ReflectiveEventBus.withModLocks(post);
    }

    static void populate(WorldGenLevel level, World world, int chunkX, int chunkZ, IChunkProvider provider) {
        if (!wanted()) return;
        long seed = level.getSeed();
        Random rand = new Random(seed);
        long a = rand.nextLong() / 2L * 2L + 1L;
        long b = rand.nextLong() / 2L * 2L + 1L;
        rand.setSeed(chunkX * a + chunkZ * b ^ seed);
        boolean decorate = !LegacyBiomes.isLegacyChunk(level, chunkX, chunkZ);
        int x = chunkX << 4, z = chunkZ << 4;
        // the arriving player's chunks first: every populated chunk of every vanilla dimension queues here
        try (var turn = dev.modding.legacyconnector.core.worldgen.GenerationTurns.turn(LOCK, level.getLevel(), chunkX, chunkZ)) {
            exclusive(() -> {
                MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Pre(provider, world, rand, chunkX, chunkZ, false));
                if (decorate) {
                    MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(world, rand, x, z));
                    MinecraftForge.ORE_GEN_BUS.post(new OreGenEvent.Pre(world, rand, x, z));
                    MinecraftForge.ORE_GEN_BUS.post(new OreGenEvent.Post(world, rand, x, z));
                    MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(world, rand, x, z));
                }
                MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Post(provider, world, rand, chunkX, chunkZ, false));
            });
        }
    }

    /**
     * {@code ChunkProviderEvent.ReplaceBiomeBlocks} for a chunk of the overworld: 1.7.10's generator posted it with the bare terrain (stone,
     * water, air) before the biomes' surface replaced the stone, and handlers reshape the terrain in the arrays. The chunk's blocks from 0 to 255
     * are handed over in 1.7.10's layout and those a handler changed are written back; the modern surface then covers the stone that is left, as
     * 1.7.10's did. Returns whether a handler denied the surface.
     */
    public static boolean surface(net.minecraft.server.level.WorldGenRegion region, net.minecraft.world.level.chunk.ChunkAccess chunk) {
        if (region.getLevel().dimension() != net.minecraft.world.level.Level.OVERWORLD
                || !MinecraftForge.EVENT_BUS.mcc$hasListeners(ReplaceBiomeBlocks.class) && !MinecraftForge.EVENT_BUS.mcc$hasListeners(ChunkProviderEvent.class)) return false;
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        boolean[] denied = new boolean[1];
        try (var turn = dev.modding.legacyconnector.core.worldgen.GenerationTurns.turn(LOCK, region.getLevel(), cx, cz)) {
            exclusive(() -> denied[0] = postSurface(World.mcc$wrap(region), chunk, cx, cz));
        } catch (RuntimeException | LinkageError e) {
            if (SURFACE_FAILS.incrementAndGet() <= 5) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldGen").warn("Surface event of chunk {} {} failed", cx, cz, e);
            }
        }
        return denied[0];
    }

    private static final java.util.concurrent.atomic.AtomicInteger SURFACE_FAILS = new java.util.concurrent.atomic.AtomicInteger();

    private static boolean postSurface(World world, net.minecraft.world.level.chunk.ChunkAccess chunk, int cx, int cz) {
        Block[] blocks = new Block[65536];
        byte[] meta = new byte[65536];
        int from = Math.max(0, chunk.getMinBuildHeight()), to = Math.min(256, chunk.getMaxBuildHeight());
        for (int y0 = from; y0 < to; y0 += 16) {
            var section = chunk.getSection(chunk.getSectionIndex(y0));
            if (section.hasOnlyAir()) continue; // 1.7.10's array holds null for air
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = y0; y < y0 + 16; y++) {
                        var state = section.getBlockState(x, y & 15, z);
                        if (state.isAir()) continue;
                        int i = (x * 16 + z) * 256 + y;
                        Block legacy = BlockBridge.legacyBlock(state);
                        if (legacy == null) legacy = Blocks.stone; // a modern rock 1.7.10 code does not know
                        else meta[i] = (byte) BlockBridge.legacyMeta(state);
                        blocks[i] = legacy;
                    }
                }
            }
        }
        BiomeGenBase[] biomes = new BiomeGenBase[256];
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) biomes[x + z * 16] = world.getBiomeGenForCoords((cx << 4) + x, (cz << 4) + z);
        Block[] oldBlocks = blocks.clone();
        byte[] oldMeta = meta.clone();
        var event = new ReplaceBiomeBlocks(world.getChunkProvider(), cx, cz, blocks, meta, biomes, world);
        MinecraftForge.EVENT_BUS.post(event);
        event.mcc$syncIds();
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int i = 0; i < blocks.length; i++) {
            if (blocks[i] == oldBlocks[i] && meta[i] == oldMeta[i]) continue;
            int y = i & 255;
            if (y < from || y >= to) continue;
            var state = blocks[i] == null ? null : BlockBridge.toModern(blocks[i], meta[i] & 15);
            if (state == null) state = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            chunk.setBlockState(pos.set((cx << 4) + (i >> 12), y, (cz << 4) + (i >> 8 & 15)), state, false);
        }
        return event.getResult() == legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event.Result.DENY;
    }

    private static boolean wanted() {
        return MinecraftForge.EVENT_BUS.mcc$hasListeners(PopulateChunkEvent.Pre.class) || MinecraftForge.EVENT_BUS.mcc$hasListeners(PopulateChunkEvent.Post.class)
                || MinecraftForge.EVENT_BUS.mcc$hasListeners(DecorateBiomeEvent.Pre.class) || MinecraftForge.EVENT_BUS.mcc$hasListeners(DecorateBiomeEvent.Post.class)
                || MinecraftForge.ORE_GEN_BUS.mcc$hasListeners(OreGenEvent.Pre.class) || MinecraftForge.ORE_GEN_BUS.mcc$hasListeners(OreGenEvent.Post.class)
                || MinecraftForge.EVENT_BUS.mcc$hasListeners(PopulateChunkEvent.class) || MinecraftForge.ORE_GEN_BUS.mcc$hasListeners(OreGenEvent.class)
                || MinecraftForge.EVENT_BUS.mcc$hasListeners(DecorateBiomeEvent.class);
    }
}

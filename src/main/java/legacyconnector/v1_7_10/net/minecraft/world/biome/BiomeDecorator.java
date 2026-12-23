package legacyconnector.v1_7_10.net.minecraft.world.biome;

import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** Per-biome decoration: counts mods tune, and the legacy passes (trees, plants) driven by them. */
public class BiomeDecorator {
    public World currentWorld;
    public Random randomGenerator;
    public int chunk_X;
    public int chunk_Z;
    public int waterlilyPerChunk;
    public int treesPerChunk;
    public int flowersPerChunk = 2;
    public int grassPerChunk = 1;
    public int deadBushPerChunk;
    public int mushroomsPerChunk;
    public int reedsPerChunk;
    public int cactiPerChunk;
    public int sandPerChunk = 1;
    public int sandPerChunk2 = 3;
    public int clayPerChunk = 1;
    public int bigMushroomsPerChunk;
    public boolean generateLakes = true;
    /** 1.6.4's decorator knew its biome (set by the constructor mods call). */
    public BiomeGenBase biome;

    public BiomeDecorator() {
    }

    public BiomeDecorator(BiomeGenBase biome) {
        this.biome = biome;
    }

    /** 1.6.4's entry point: decorates the chunk at the given corner for this decorator's biome. */
    public void decorate(World world, Random random, int chunkX, int chunkZ) {
        decorateChunk(world, random, biome, chunkX, chunkZ);
    }

    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator dirtGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.dirt, 32);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator gravelGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.gravel, 32);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator coalGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.coal_ore, 16);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator ironGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.iron_ore, 8);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator goldGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.gold_ore, 8);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator redstoneGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.redstone_ore, 7);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator diamondGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.diamond_ore, 7);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator lapisGen = minable(legacyconnector.v1_7_10.net.minecraft.init.Blocks.lapis_ore, 6);
    // the plant generators 1.7.10's constructor made; mods' decorators call them (Mystcraft's ages: they were null)
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenFlowers yellowFlowerGen =
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenFlowers(legacyconnector.v1_7_10.net.minecraft.init.Blocks.yellow_flower);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator mushroomBrownGen =
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenFlowers(legacyconnector.v1_7_10.net.minecraft.init.Blocks.brown_mushroom);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator mushroomRedGen =
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenFlowers(legacyconnector.v1_7_10.net.minecraft.init.Blocks.red_mushroom);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator clayGen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenClay(4);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator sandGen =
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenSand(legacyconnector.v1_7_10.net.minecraft.init.Blocks.sand, 7);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator gravelAsSandGen =
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenSand(legacyconnector.v1_7_10.net.minecraft.init.Blocks.gravel, 6);
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator reedGen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenReed();
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator cactusGen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenCactus();
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator waterlilyGen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenWaterlily();
    protected legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator bigMushroomGen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenBigMushroom();

    private static legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator minable(legacyconnector.v1_7_10.net.minecraft.block.Block block, int size) {
        return new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenMinable(block, size);
    }

    /** {@code count} veins at heights spread evenly between the bounds. */
    protected void genStandardOre1(int count, legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator gen, int minY, int maxY) {
        if (maxY <= minY) return;
        for (int i = 0; i < count; i++) {
            int x = chunk_X + randomGenerator.nextInt(16);
            int y = randomGenerator.nextInt(maxY - minY) + minY;
            int z = chunk_Z + randomGenerator.nextInt(16);
            gen.generate(currentWorld, randomGenerator, x, y, z);
        }
    }

    /** {@code count} veins at heights clustered around {@code center} (a triangle of width 2 * spread). */
    protected void genStandardOre2(int count, legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator gen, int center, int spread) {
        if (spread <= 0) return;
        for (int i = 0; i < count; i++) {
            int x = chunk_X + randomGenerator.nextInt(16);
            int y = randomGenerator.nextInt(spread) + randomGenerator.nextInt(spread) + (center - spread);
            int z = chunk_Z + randomGenerator.nextInt(16);
            gen.generate(currentWorld, randomGenerator, x, y, z);
        }
    }

    /**
     * Vanilla's ore pass (dirt, gravel, coal, iron, gold, redstone, diamond and lapis veins), each gated by Forge's ore event. The
     * modern overworld has its own ores; mods call this from their dimensions' decorators.
     */
    protected void generateOres() {
        var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.ORE_GEN_BUS;
        bus.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.Pre(currentWorld, randomGenerator, chunk_X, chunk_Z));
        if (ore(dirtGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.DIRT)) genStandardOre1(20, dirtGen, 0, 256);
        if (ore(gravelGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.GRAVEL)) genStandardOre1(10, gravelGen, 0, 256);
        if (ore(coalGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.COAL)) genStandardOre1(20, coalGen, 0, 128);
        if (ore(ironGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.IRON)) genStandardOre1(20, ironGen, 0, 64);
        if (ore(goldGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.GOLD)) genStandardOre1(2, goldGen, 0, 32);
        if (ore(redstoneGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.REDSTONE)) genStandardOre1(8, redstoneGen, 0, 16);
        if (ore(diamondGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.DIAMOND)) genStandardOre1(1, diamondGen, 0, 16);
        if (ore(lapisGen, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.LAPIS)) genStandardOre2(1, lapisGen, 16, 16);
        bus.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.Post(currentWorld, randomGenerator, chunk_X, chunk_Z));
    }

    private boolean ore(legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenerator gen,
            legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType type) {
        return gen != null && legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.TerrainGen.generateOre(currentWorld, randomGenerator, gen, chunk_X, chunk_Z, type);
    }

    /**
     * Synchronized: a biome's decorator is one object for every dimension the biome generates in (vanilla biomes in the overworld and in mod
     * dimensions), and those generate on parallel workers; another thread waits for its turn. A decorate that re-enters on its own thread still
     * fails as in 1.7.10.
     */
    public synchronized void decorateChunk(World world, Random random, BiomeGenBase biome, int chunkX, int chunkZ) {
        if (currentWorld != null) throw new RuntimeException("Already decorating!!");
        this.currentWorld = world;
        this.randomGenerator = random;
        this.chunk_X = chunkX;
        this.chunk_Z = chunkZ;
        try {
            if (OVERRIDES_DECORATE.get(getClass())) {
                mcc$current = biome;
                decorate();
            } else {
                genDecorations(biome);
            }
        } finally {
            this.currentWorld = null;
            this.randomGenerator = null;
            mcc$current = null;
        }
    }

    private BiomeGenBase mcc$current;

    /** Whether a mod's decorator replaced the 1.6.4 {@code decorate()} (1.7.10 calls its {@code genDecorations(biome)} instead). */
    private static final ClassValue<Boolean> OVERRIDES_DECORATE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != BiomeDecorator.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("decorate");
                    return true;
                } catch (NoSuchMethodException e) {
                    // keep looking up the hierarchy
                }
            }
            return false;
        }
    };

    /** 1.6.4's {@code decorate()}: the decoration passes of the chunk being decorated (mod decorators override it and call super). */
    protected void decorate() {
        genDecorations(mcc$current != null ? mcc$current : biome);
    }

    /**
     * The legacy decoration passes that shape a biome's look: trees from the biome's own tree generator and plants
     * from its grass generator, each gated by Forge's DecorateBiomeEvent. Ores, sand, clay, flowers, mushrooms and
     * the other small features come from the modern biome definition.
     */
    protected void genDecorations(BiomeGenBase biome) {
        var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        // the decoration's own world, random and chunk: what it generates can decorate again through this shared decorator
        // and reset the fields (Fisk's ore generation got a null random in the Post event, in Twilight Forest)
        World world = currentWorld;
        Random rand = randomGenerator;
        int cx = chunk_X, cz = chunk_Z;
        bus.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Pre(world, rand, cx, cz));
        // vanilla's ore pass came next; the modern biome makes the ores, but mods generate theirs from its events (Fisk's ores)
        // A mod dimension's generator never runs the modern biome's own features (ores, sand and clay discs, flowers, springs...): the
        // legacy decorator makes them as 1.7.10 did. The vanilla dimensions and the overworld presets still get them from the modern biome.
        boolean own = ownsDecoration(world);
        if (own) {
            generateOres();
            sandAndClay(world, rand, cx, cz);
        } else {
            var ores = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.ORE_GEN_BUS;
            ores.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.Pre(world, rand, cx, cz));
            ores.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.OreGenEvent.Post(world, rand, cx, cz));
        }
        // the modern biome makes these; mods generate theirs from the events (Botania's flowers on FLOWERS)
        if (!own) decorations(world, rand, cx, cz, "SAND", "CLAY", "SAND_PASS2");
        int trees = treesPerChunk;
        if (rand.nextInt(10) == 0) trees++;
        if (trees > 0 && legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.TerrainGen.decorate(world, rand, cx, cz,
                legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.TREE)) {
            for (int i = 0; i < trees; i++) {
                int x = cx + rand.nextInt(16) + 8;
                int z = cz + rand.nextInt(16) + 8;
                int y = world.getHeightValue(x, z);
                var tree = biome.getRandomWorldGenForTrees(rand);
                if (tree == null) continue;
                if (tree instanceof legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenAbstractTree t) {
                    t.setScale(1.0, 1.0, 1.0);
                    if (t.generate(world, rand, x, y, z)) t.func_150524_b(world, rand, x, y, z);
                } else {
                    tree.generate(world, rand, x, y, z);
                }
            }
        }
        if (!own) decorations(world, rand, cx, cz, "BIG_SHROOM", "FLOWERS");
        if (grassPerChunk > 0 && legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.TerrainGen.decorate(world, rand, cx, cz,
                legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.GRASS)) {
            for (int i = 0; i < grassPerChunk; i++) {
                int x = cx + rand.nextInt(16) + 8;
                int z = cz + rand.nextInt(16) + 8;
                int top = world.getHeightValue(x, z) * 2;
                if (top <= 0) continue;
                int y = rand.nextInt(top);
                var gen = biome.getRandomWorldGenForGrass(rand);
                if (gen != null) gen.generate(world, rand, x, y, z);
            }
        }
        if (own) smallFeatures(world, rand, cx, cz, biome);
        else decorations(world, rand, cx, cz, "DEAD_BUSH", "LILYPAD", "SHROOM", "REED", "PUMPKIN", "CACTUS", "LAKE");
        bus.post(new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Post(world, rand, cx, cz));
    }

    /** Whether the world is a mod dimension (its terrain is the mod's chunk provider; no modern biome features run there). */
    private static boolean ownsDecoration(World world) {
        try {
            var provider = World.mcc$get$provider(world);
            if (provider == null) return false;
            int id = provider.dimensionId;
            return id != -1 && id != 0 && id != 1;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private void decorations(World w, Random r, int cx, int cz, String... types) {
        for (String type : types) decorates(w, r, cx, cz, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.valueOf(type));
    }

    private boolean decorates(World w, Random r, int cx, int cz, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType t) {
        return legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.TerrainGen.decorate(w, r, cx, cz, t);
    }

    /** Vanilla's sand, clay and gravel discs, before the trees. */
    private void sandAndClay(World w, Random r, int cx, int cz) {
        var t = legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.SAND;
        if (decorates(w, r, cx, cz, t)) {
            for (int i = 0; i < sandPerChunk2; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                sandGen.generate(w, r, x, w.getTopSolidOrLiquidBlock(x, z), z);
            }
        }
        if (decorates(w, r, cx, cz, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.CLAY)) {
            for (int i = 0; i < clayPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                clayGen.generate(w, r, x, w.getTopSolidOrLiquidBlock(x, z), z);
            }
        }
        if (decorates(w, r, cx, cz, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.SAND_PASS2)) {
            for (int i = 0; i < sandPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                gravelAsSandGen.generate(w, r, x, w.getTopSolidOrLiquidBlock(x, z), z);
            }
        }
    }

    /** Vanilla's flowers, mushrooms, reeds, cacti, pumpkins and springs, after the trees and grass. */
    private void smallFeatures(World w, Random r, int cx, int cz, BiomeGenBase biome) {
        if (bigMushroomsPerChunk > 0 && decorates(w, r, cx, cz, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.BIG_SHROOM)) {
            for (int i = 0; i < bigMushroomsPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                bigMushroomGen.generate(w, r, x, w.getHeightValue(x, z), z);
            }
        }
        var ev = legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType.values();
        if (decorates(w, r, cx, cz, ev[5])) { // FLOWERS
            for (int i = 0; i < flowersPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                int y = r.nextInt(w.getHeightValue(x, z) + 32);
                // the biome's flower (dandelion or poppy by default; modded biomes name their own)
                String name = biome.func_150572_a(r, x, y, z);
                var flower = name == null ? null : legacyconnector.v1_7_10.net.minecraft.block.BlockFlower.func_149857_e(name);
                if (flower != null && flower.getMaterial() != legacyconnector.v1_7_10.net.minecraft.block.material.Material.air) {
                    var gen = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenFlowers(flower);
                    gen.func_150550_a(flower, legacyconnector.v1_7_10.net.minecraft.block.BlockFlower.func_149856_f(name));
                    gen.generate(w, r, x, y, z);
                } else {
                    yellowFlowerGen.generate(w, r, x, y, z);
                }
            }
        }
        if (deadBushPerChunk > 0 && decorates(w, r, cx, cz, ev[3])) { // DEAD_BUSH
            var bush = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenDeadBush(legacyconnector.v1_7_10.net.minecraft.init.Blocks.deadbush);
            for (int i = 0; i < deadBushPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                int top = w.getHeightValue(x, z) * 2;
                if (top > 0) bush.generate(w, r, x, r.nextInt(top), z);
            }
        }
        if (waterlilyPerChunk > 0 && decorates(w, r, cx, cz, ev[4])) { // LILYPAD
            for (int i = 0; i < waterlilyPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                int top = w.getHeightValue(x, z) * 2;
                if (top <= 0) continue;
                int y = r.nextInt(top);
                while (y > 0 && w.isAirBlock(x, y - 1, z)) y--;
                waterlilyGen.generate(w, r, x, y, z);
            }
        }
        if (decorates(w, r, cx, cz, ev[12])) { // SHROOM
            for (int i = 0; i < mushroomsPerChunk; i++) {
                if (r.nextInt(4) == 0) {
                    int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                    mushroomBrownGen.generate(w, r, x, w.getHeightValue(x, z), z);
                }
                if (r.nextInt(8) == 0) {
                    int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                    int top = w.getHeightValue(x, z) * 2;
                    if (top > 0) mushroomRedGen.generate(w, r, x, r.nextInt(top), z);
                }
            }
            if (r.nextInt(4) == 0) mushroomBrownGen.generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(128), cz + r.nextInt(16) + 8);
            if (r.nextInt(8) == 0) mushroomRedGen.generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(128), cz + r.nextInt(16) + 8);
        }
        if (decorates(w, r, cx, cz, ev[9])) { // REED
            for (int i = 0; i < reedsPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                int top = w.getHeightValue(x, z) * 2;
                if (top > 0) reedGen.generate(w, r, x, r.nextInt(top), z);
            }
            for (int i = 0; i < 10; i++) reedGen.generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(128), cz + r.nextInt(16) + 8);
        }
        if (decorates(w, r, cx, cz, ev[8]) && r.nextInt(32) == 0) { // PUMPKIN
            new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenPumpkin().generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(128), cz + r.nextInt(16) + 8);
        }
        if (cactiPerChunk > 0 && decorates(w, r, cx, cz, ev[1])) { // CACTUS
            for (int i = 0; i < cactiPerChunk; i++) {
                int x = cx + r.nextInt(16) + 8, z = cz + r.nextInt(16) + 8;
                int top = w.getHeightValue(x, z) * 2;
                if (top > 0) cactusGen.generate(w, r, x, r.nextInt(top), z);
            }
        }
        if (generateLakes && decorates(w, r, cx, cz, ev[7])) { // LAKE: the water and lava springs
            var water = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenLiquids(legacyconnector.v1_7_10.net.minecraft.init.Blocks.flowing_water);
            var lava = new legacyconnector.v1_7_10.net.minecraft.world.gen.feature.WorldGenLiquids(legacyconnector.v1_7_10.net.minecraft.init.Blocks.flowing_lava);
            for (int i = 0; i < 50; i++) {
                water.generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(r.nextInt(248) + 8), cz + r.nextInt(16) + 8);
            }
            for (int i = 0; i < 20; i++) {
                lava.generate(w, r, cx + r.nextInt(16) + 8, r.nextInt(r.nextInt(r.nextInt(240) + 8) + 8), cz + r.nextInt(16) + 8);
            }
        }
    }
}

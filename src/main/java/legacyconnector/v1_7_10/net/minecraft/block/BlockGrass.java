package legacyconnector.v1_7_10.net.minecraft.block;

/**
 * Hand-written from the generated shell of the 1.7.10 class {@code net.minecraft.block.BlockGrass}: correct type hierarchy for {@code instanceof}
 * checks and subclassing, legacy constructors, inherited default behaviour. Vanilla grass itself ticks and takes bone meal as the modern
 * block; mods that call its tick or bone meal for their own block (or subclass it) get 1.7.10's (see below).
 */
public class BlockGrass extends legacyconnector.v1_7_10.net.minecraft.block.Block implements legacyconnector.v1_7_10.net.minecraft.block.IGrowable {
    public BlockGrass(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockGrass(legacyconnector.v1_7_10.net.minecraft.block.material.Material material) {
        super(material);
    }

    protected BlockGrass() {
        this(legacyconnector.v1_7_10.net.minecraft.block.material.Material.grass);
    }

    @Override
    public boolean canFertilize(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, boolean isClient) {
        return true;
    }

    @Override
    public boolean shouldFertilize(legacyconnector.v1_7_10.net.minecraft.world.World world, java.util.Random random, int x, int y, int z) {
        return true;
    }

    /**
     * 1.7.10 bone meal on grass: 128 walks across grass from the block above, each ending in a tuft of tall grass (or, one in eight, the
     * biome's flower). Bone meal on vanilla grass runs on the modern block; this runs when a mod calls it (a mod's grass-like block that
     * delegates to {@code Blocks.grass.fertilize} at its own position, which did nothing before) and for a mod subclass.
     */
    @Override
    public void fertilize(legacyconnector.v1_7_10.net.minecraft.world.World world, java.util.Random random, int x, int y, int z) {
        mcc$growGrass(world, random, x, y, z, null);
    }

    /** The bone meal walk; {@code alsoWalkable} is a block that counts as grass for the walk besides {@code Blocks.grass} (may be null). */
    public static void mcc$growGrass(legacyconnector.v1_7_10.net.minecraft.world.World world, java.util.Random random, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraft.block.Block alsoWalkable) {
        if (world == null || world.isRemote) return;
        Block grass = legacyconnector.v1_7_10.net.minecraft.init.Blocks.grass;
        BlockTallGrass tallgrass = legacyconnector.v1_7_10.net.minecraft.init.Blocks.tallgrass;
        walks:
        for (int l = 0; l < 128; l++) {
            int i1 = x, j1 = y + 1, k1 = z;
            for (int l1 = 0; l1 < l / 16; l1++) {
                i1 += random.nextInt(3) - 1;
                j1 += (random.nextInt(3) - 1) * random.nextInt(3) / 2;
                k1 += random.nextInt(3) - 1;
                Block below = world.getBlock(i1, j1 - 1, k1);
                if (below != grass && (alsoWalkable == null || below != alsoWalkable) || world.getBlock(i1, j1, k1).isNormalCube()) continue walks;
            }
            if (world.getBlock(i1, j1, k1).getMaterial() != legacyconnector.v1_7_10.net.minecraft.block.material.Material.air) continue;
            if (random.nextInt(8) != 0) {
                if (tallgrass.canBlockStay(world, i1, j1, k1)) world.setBlock(i1, j1, k1, tallgrass, 1, 3);
            } else {
                var biome = world.getBiomeGenForCoords(i1, k1);
                if (biome != null) biome.plantFlower(world, random, i1, j1, k1);
            }
        }
    }

    /**
     * 1.7.10's grass tick: in the dark (light above under 4, through a block that blocks light) it turns to dirt, in daylight (9+) it spreads
     * to plain dirt nearby. Vanilla grass ticks as the modern block; this runs when a mod's block delegates to {@code Blocks.grass.updateTick}
     * at its own position (the modern tick ignored it) and for a mod subclass.
     */
    @Override
    public void updateTick(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, java.util.Random random) {
        if (mcc$vanilla != null && world != null && world.getBlock(x, y, z) == this) {
            super.updateTick(world, x, y, z, random);
            return;
        }
        // a coremod place (CoremodSitesGen.GRASS_SPREAD): a hook runs the grass tick in 1.7.10's stead
        if (world != null && !world.isRemote && dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesGen.spreadTick(world, x, y, z, random, this)) return;
        mcc$grassTick(world, x, y, z, random, legacyconnector.v1_7_10.net.minecraft.init.Blocks.dirt);
    }

    /** The 1.7.10 grass tick at the position, turning the block there into {@code decayTo} in the dark. */
    public static void mcc$grassTick(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, java.util.Random random,
            legacyconnector.v1_7_10.net.minecraft.block.Block decayTo) {
        if (world == null || world.isRemote) return;
        Block dirt = legacyconnector.v1_7_10.net.minecraft.init.Blocks.dirt;
        if (world.getBlockLightValue(x, y + 1, z) < 4 && world.getBlockLightOpacity(x, y + 1, z) > 2) {
            world.setBlock(x, y, z, decayTo);
        } else if (world.getBlockLightValue(x, y + 1, z) >= 9) {
            for (int l = 0; l < 4; l++) {
                int i1 = x + random.nextInt(3) - 1, j1 = y + random.nextInt(5) - 3, k1 = z + random.nextInt(3) - 1;
                Block above = world.getBlock(i1, j1 + 1, k1);
                if (world.getBlock(i1, j1, k1) == dirt && world.getBlockMetadata(i1, j1, k1) == 0 && world.getBlockLightValue(i1, j1 + 1, k1) >= 4
                        && above.getLightOpacity(world, i1, j1 + 1, k1) <= 2) {
                    world.setBlock(i1, j1, k1, legacyconnector.v1_7_10.net.minecraft.init.Blocks.grass);
                }
            }
        }
    }

    /** The icon of a placed block's side; the last thing of 1.7.10's method is a coremod place (CoremodSitesBlockRender.GRASS_ICON). */
    @Override
    public legacyconnector.v1_7_10.net.minecraft.util.IIcon getIcon(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z, int side) {
        legacyconnector.v1_7_10.net.minecraft.util.IIcon icon = super.getIcon(world, x, y, z, side);
        return dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesBlockRender.GRASS_ICON.listed() ? dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesBlockRender.grassIcon(icon, this, world, x, y, z, side) : icon;
    }

    /** The tinted overlay drawn over the dirt of grass sides ({@code grass_side_overlay}). */
    public static legacyconnector.v1_7_10.net.minecraft.util.IIcon getIconSideOverlay() {
        return mcc$vanillaIcon("grass_side_overlay");
    }

    @Override
    public int getRenderColor(int meta) {
        return 0x7CBD6B;
    }

    @Override
    public int colorMultiplier(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return world.mcc$blockTint(x, y, z, 0);
    }
}

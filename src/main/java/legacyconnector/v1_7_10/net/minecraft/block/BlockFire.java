package legacyconnector.v1_7_10.net.minecraft.block;

/**
 * Hand-written from the generated shell of the 1.7.10 class {@code net.minecraft.block.BlockFire}: correct type hierarchy for {@code instanceof} checks and
 * subclassing, legacy constructors, inherited default behaviour.
 * Vanilla fire spreading is not ported; mods' fire blocks get the rest of vanilla fire's behaviour (see below).
 */
public class BlockFire extends legacyconnector.v1_7_10.net.minecraft.block.Block {
    public BlockFire(dev.modding.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
    }

    protected BlockFire(legacyconnector.v1_7_10.net.minecraft.block.material.Material material) {
        super(material);
    }

    protected BlockFire() {
        this(legacyconnector.v1_7_10.net.minecraft.block.material.Material.fire);
    }

    /** Fire re-ticks every 30 ticks. */
    @Override
    public int tickRate() {
        return 30;
    }

    // ------------------------------------------------------------------ 1.7.10 fire behaviour for mods' fire blocks (subclasses)
    // A mod's fire (AbyssalCraft's mimic, coralium and dread fire, ...) inherited these from vanilla BlockFire: no collision, no drop, the first
    // scheduled tick when lit (without it a fire that only burns out in its own updateTick burned forever), going out without support, and its
    // crackle and smoke. The wrapper of vanilla fire (mcc$vanilla) keeps the plain Block answers, which ask the modern fire block.

    @Override
    public legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB getCollisionBoundingBoxFromPool(legacyconnector.v1_7_10.net.minecraft.world.World world,
            int x, int y, int z) {
        return mcc$vanilla != null ? super.getCollisionBoundingBoxFromPool(world, x, y, z) : null;
    }

    @Override
    public int quantityDropped(java.util.Random random) {
        return 0;
    }

    /** Never a target of the crosshair or a mod's ray trace, vanilla fire included (1.7.10's BlockFire answered false for both). */
    @Override
    public boolean isCollidable() {
        return false;
    }

    @Override
    public legacyconnector.v1_7_10.net.minecraft.block.material.MapColor getMapColor(int meta) {
        return mcc$vanilla != null ? super.getMapColor(meta) : legacyconnector.v1_7_10.net.minecraft.block.material.MapColor.tntColor;
    }

    /** Vanilla's private {@code canNeighborBurn}: a burnable block on any side. */
    private boolean mcc$neighborBurns(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        for (var face : legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS) {
            if (canCatchFire(world, x - face.offsetX, y - face.offsetY, z - face.offsetZ, face)) return true;
        }
        return false;
    }

    private boolean mcc$supported(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        return legacyconnector.v1_7_10.net.minecraft.world.World.doesBlockHaveSolidTopSurface(world, x, y - 1, z) || mcc$neighborBurns(world, x, y, z);
    }

    @Override
    public boolean canPlaceBlockAt(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        return mcc$vanilla != null ? super.canPlaceBlockAt(world, x, y, z) : mcc$supported(world, x, y, z);
    }

    @Override
    public void onNeighborBlockChange(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraft.block.Block neighbor) {
        if (mcc$vanilla != null) {
            super.onNeighborBlockChange(world, x, y, z, neighbor);
            return;
        }
        if (!mcc$supported(world, x, y, z)) world.setBlockToAir(x, y, z);
    }

    /** Lit: goes out without support, else its first update comes after {@code tickRate + 0..9} ticks (vanilla's portal check left out). */
    @Override
    public void onBlockAdded(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        if (mcc$vanilla != null) {
            super.onBlockAdded(world, x, y, z);
            return;
        }
        if (!mcc$supported(world, x, y, z)) world.setBlockToAir(x, y, z);
        else world.scheduleBlockUpdate(x, y, z, this, tickRate(world) + world.rand.nextInt(10));
    }

    @Override
    public void randomDisplayTick(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, java.util.Random random) {
        if (mcc$vanilla != null) {
            super.randomDisplayTick(world, x, y, z, random);
            return;
        }
        if (random.nextInt(24) == 0) {
            world.playSound(x + 0.5F, y + 0.5F, z + 0.5F, "fire.fire", 1.0F + random.nextFloat(), random.nextFloat() * 0.7F + 0.3F, false);
        }
        var up = legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.UP;
        if (!legacyconnector.v1_7_10.net.minecraft.world.World.doesBlockHaveSolidTopSurface(world, x, y - 1, z) && !canCatchFire(world, x, y - 1, z, up)) {
            if (canCatchFire(world, x - 1, y, z, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.EAST)) {
                for (int i = 0; i < 2; i++) world.spawnParticle("largesmoke", x + random.nextFloat() * 0.1F, y + random.nextFloat(), z + random.nextFloat(), 0, 0, 0);
            }
            if (canCatchFire(world, x + 1, y, z, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.WEST)) {
                for (int i = 0; i < 2; i++) world.spawnParticle("largesmoke", x + 1 - random.nextFloat() * 0.1F, y + random.nextFloat(), z + random.nextFloat(), 0, 0, 0);
            }
            if (canCatchFire(world, x, y, z - 1, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.SOUTH)) {
                for (int i = 0; i < 2; i++) world.spawnParticle("largesmoke", x + random.nextFloat(), y + random.nextFloat(), z + random.nextFloat() * 0.1F, 0, 0, 0);
            }
            if (canCatchFire(world, x, y, z + 1, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.NORTH)) {
                for (int i = 0; i < 2; i++) world.spawnParticle("largesmoke", x + random.nextFloat(), y + random.nextFloat(), z + 1 - random.nextFloat() * 0.1F, 0, 0, 0);
            }
            if (canCatchFire(world, x, y + 1, z, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.DOWN)) {
                for (int i = 0; i < 2; i++) world.spawnParticle("largesmoke", x + random.nextFloat(), y + 1 - random.nextFloat() * 0.1F, z + random.nextFloat(), 0, 0, 0);
            }
        } else {
            for (int i = 0; i < 3; i++) world.spawnParticle("largesmoke", x + random.nextFloat(), y + random.nextFloat() * 0.5F + 0.5F, z + random.nextFloat(), 0, 0, 0);
        }
    }

    private static final java.util.Map<legacyconnector.v1_7_10.net.minecraft.block.Block, int[]> FIRE_INFO = new java.util.concurrent.ConcurrentHashMap<>();

    /** How readily fire spreads onto the block ({@code encouragement}) and how fast it burns away ({@code flammability}). */
    public void setFireInfo(legacyconnector.v1_7_10.net.minecraft.block.Block block, int encouragement, int flammability) {
        if (block == null) return;
        FIRE_INFO.put(block, new int[] {encouragement, flammability});
    }

    /** 1.7.10's id-keyed {@code func_149842_a(blockId, encouragement, flammability)}: the same as {@link #setFireInfo} for the block with that id. */
    public void func_149842_a(int blockId, int encouragement, int flammability) {
        setFireInfo(Block.getBlockById(blockId), encouragement, flammability);
    }

    /**
     * Phantom fields: 1.2.5 and 1.4.7 {@code chanceToEncourageFire} and {@code abilityToCatchFire}, the fire odds by block id (mods reach them by
     * field position or name). Reading builds the array from the odds the game uses now; writing an array sets the odds of every block whose
     * entry differs, in this table and in the modern fire block (so a mod that zeroes both arrays to stop fire spreading, and puts the saved
     * copies back later, does that).
     */
    @Deprecated
    private int[] chanceToEncourageFire;
    @Deprecated
    private int[] abilityToCatchFire;

    public static int[] mcc$get$chanceToEncourageFire(BlockFire self) {
        return mcc$oddsArray(0);
    }

    public static void mcc$set$chanceToEncourageFire(BlockFire self, int[] odds) {
        mcc$applyOdds(self, odds, 0);
    }

    public static int[] mcc$get$abilityToCatchFire(BlockFire self) {
        return mcc$oddsArray(1);
    }

    public static void mcc$set$abilityToCatchFire(BlockFire self, int[] odds) {
        mcc$applyOdds(self, odds, 1);
    }

    /** {encouragement, flammability} of the block with that legacy id, or null for an empty id. */
    private static int[] mcc$odds(int id) {
        legacyconnector.v1_7_10.net.minecraft.block.Block block = Block.getBlockById(id);
        net.minecraft.world.level.block.Block modern = block == null ? null : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.modernBlock(block);
        if (modern == null || modern == net.minecraft.world.level.block.Blocks.AIR) return null;
        int[] info = FIRE_INFO.get(block);
        if (info != null) return info.clone();
        var state = modern.defaultBlockState();
        var level = net.minecraft.world.level.EmptyBlockGetter.INSTANCE;
        return new int[] {state.getFireSpreadSpeed(level, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.UP),
                state.getFlammability(level, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.UP)};
    }

    private static int[] mcc$oddsArray(int which) {
        int[] out = new int[4096];
        for (int id = 1; id < out.length; id++) {
            int[] odds = mcc$odds(id);
            if (odds != null) out[id] = odds[which];
        }
        return out;
    }

    private static volatile java.lang.reflect.Method mcc$setFlammableMethod;

    private static void mcc$setFlammable(net.minecraft.world.level.block.Block block, int encouragement, int flammability) {
        if (block == null) return;
        try {
            java.lang.reflect.Method method = mcc$setFlammableMethod;
            if (method == null) {
                method = dev.modding.legacyconnector.core.util.SrgReflect.method(net.minecraft.world.level.block.FireBlock.class,
                        "setFlammable", net.minecraft.world.level.block.Block.class, int.class, int.class);
                mcc$setFlammableMethod = method;
            }
            method.invoke(net.minecraft.world.level.block.Blocks.FIRE, block, encouragement, flammability);
        } catch (Throwable ignored) {}
    }

    private static void mcc$applyOdds(BlockFire self, int[] array, int which) {
        if (array == null) return;
        for (int id = 1; id < array.length; id++) {
            int[] odds = mcc$odds(id);
            if (odds == null || odds[which] == array[id]) continue;
            odds[which] = array[id];
            legacyconnector.v1_7_10.net.minecraft.block.Block block = Block.getBlockById(id);
            self.setFireInfo(block, odds[0], odds[1]);
            mcc$setFlammable(dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.modernBlock(block), odds[0], odds[1]);
        }
    }

    public int getEncouragement(legacyconnector.v1_7_10.net.minecraft.block.Block block) {
        int[] info = FIRE_INFO.get(block);
        return info == null ? 0 : info[0];
    }

    public int getFlammability(legacyconnector.v1_7_10.net.minecraft.block.Block block) {
        int[] info = FIRE_INFO.get(block);
        return info == null ? 0 : info[1];
    }

    private legacyconnector.v1_7_10.net.minecraft.util.IIcon[] iconArray;

    @Override
    public void registerBlockIcons(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister register) {
        iconArray = new legacyconnector.v1_7_10.net.minecraft.util.IIcon[] {register.registerIcon(getTextureName() + "_layer_0"),
                register.registerIcon(getTextureName() + "_layer_1")};
    }

    /** The two animated fire layers (0, 1) that the fire renderer draws. */
    public legacyconnector.v1_7_10.net.minecraft.util.IIcon getFireIcon(int layer) {
        if (iconArray != null && layer >= 0 && layer < iconArray.length && iconArray[layer] != null) return iconArray[layer];
        return mcc$vanillaIcon(layer == 1 ? "fire_layer_1" : "fire_layer_0");
    }

    @Override
    public legacyconnector.v1_7_10.net.minecraft.util.IIcon getIcon(int side, int meta) {
        return getFireIcon(0);
    }

    /** Forge: whether fire can burn the block at the position from that face. */
    public boolean canCatchFire(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection face) {
        return world.getBlock(x, y, z).isFlammable(world, x, y, z, face);
    }

    /** Forge: the larger of {@code oldChance} and how readily the block at the position spreads fire from that face. */
    public int getChanceToEncourageFire(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z, int oldChance,
            legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection face) {
        int chance = world.getBlock(x, y, z).getFireSpreadSpeed(world, x, y, z, face);
        return Math.max(chance, oldChance);
    }

    /** 1.6.4 Forge: whether the block at the position catches fire from the given side. */
    public boolean canBlockCatchFire(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection face) {
        return canCatchFire(world, x, y, z, face);
    }

    /** Vanilla 1.7.10: {@code canBlockCatchFire}, the face-less check. */
    public boolean canBlockCatchFire(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return canCatchFire(world, x, y, z, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.UP);
    }
}

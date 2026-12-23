package legacyconnector.v1_7_10.net.minecraft.entity.monster;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** 1.7.10 enderman: the carried block id and metadata are in watcher slots 16 and 17, the screaming flag in slot 18. */
public class EntityEnderman extends EntityMob {
    /** The id of the speed modifier an angry enderman gets (vanilla's, so mods can find and remove it). */
    public static final java.util.UUID attackingSpeedBoostModifierUUID = java.util.UUID.fromString("020E0DFB-87AE-4653-9556-831010E291A0");
    /** 1.4.7-1.7.10: indexed by block id (4096 slots; the 1.6.4 and older arrays had 256, mods index it with Block ids). */
    public static final boolean[] carriableBlocks = new boolean[4096];
    /**
     * Forge 1.7.10's carriable set (a Forge-added field, so mods find it by this name at runtime: BetterStorage's Frienderman swaps it by
     * reflection while it picks a block up). {@link #setCarriable} and {@link #getCarriable} go through whatever map the field holds.
     */
    private static java.util.IdentityHashMap<Block, Boolean> carriable;

    static {
        carriable();
    }

    /** View of a modern vanilla mob (mods test and cast vanilla mobs against this class). */
    public EntityEnderman(net.minecraft.world.entity.LivingEntity modern) {
        super(modern);
    }

    public EntityEnderman(World world) {
        super(world);
        setSize(0.6F, 2.9F);
    }

    /** Teleports to a random spot within 32 blocks, to ground it can stand on (the modern enderman's own teleport rules). */
    protected boolean teleportRandomly() {
        if (mcc$entity instanceof net.minecraft.world.entity.LivingEntity e) {
            var r = e.getRandom();
            return teleportTo(e.getX() + (r.nextDouble() - 0.5) * 64.0, e.getY() + (r.nextInt(64) - 32), e.getZ() + (r.nextDouble() - 0.5) * 64.0);
        }
        return false;
    }

    /** Teleports to the spot (or the ground below it) when the destination is free of blocks and liquid and no mod cancels the ender teleport event; false when it stays. */
    protected boolean teleportTo(double x, double y, double z) {
        return mcc$entity instanceof net.minecraft.world.entity.LivingEntity e && dev.modding.legacyconnector.core.EnderTeleports.teleport(e, x, y, z);
    }

    /** Which blocks endermen may pick up; mods add their own. */
    public static void setCarriable(Block block, boolean value) {
        if (block == null) return;
        carriable().put(block, value);
        int id = Block.getIdFromBlock(block);
        if (id >= 0 && id < carriableBlocks.length) carriableBlocks[id] = value;
    }

    public static boolean getCarriable(Block block) {
        if (block == null) return false;
        Boolean b = carriable().get(block);
        return b != null && b;
    }

    /** The current map, created with vanilla's carriable blocks on first use (Forge filled it in EntityEnderman's static initializer). */
    private static synchronized java.util.IdentityHashMap<Block, Boolean> carriable() {
        if (carriable == null) {
            carriable = new java.util.IdentityHashMap<>();
            Block[] vanilla = {legacyconnector.v1_7_10.net.minecraft.init.Blocks.grass, legacyconnector.v1_7_10.net.minecraft.init.Blocks.dirt,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.sand, legacyconnector.v1_7_10.net.minecraft.init.Blocks.gravel,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.yellow_flower, legacyconnector.v1_7_10.net.minecraft.init.Blocks.red_flower,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.brown_mushroom, legacyconnector.v1_7_10.net.minecraft.init.Blocks.red_mushroom,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.tnt, legacyconnector.v1_7_10.net.minecraft.init.Blocks.cactus,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.clay, legacyconnector.v1_7_10.net.minecraft.init.Blocks.pumpkin,
                    legacyconnector.v1_7_10.net.minecraft.init.Blocks.melon_block, legacyconnector.v1_7_10.net.minecraft.init.Blocks.mycelium};
            for (Block b : vanilla) {
                if (b == null) continue;
                carriable.put(b, true);
                int id = Block.getIdFromBlock(b);
                if (id >= 0 && id < carriableBlocks.length) carriableBlocks[id] = true;
            }
        }
        return carriable;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(16, (byte) 0);
        dataWatcher.addObject(17, (byte) 0);
        dataWatcher.addObject(18, (byte) 0);
    }

    /** The modern enderman this is a view of (null for a mod's enderman, which keeps the legacy watcher). */
    private net.minecraft.world.entity.monster.EnderMan mcc$enderman() {
        return mcc$entity instanceof net.minecraft.world.entity.monster.EnderMan e && !mcc$hosted() ? e : null;
    }

    /** The block it carries (air when none). */
    public void setCarriedBlock(Block block) {
        var e = mcc$enderman();
        if (e != null) {
            e.setCarriedBlock(block == null || block == legacyconnector.v1_7_10.net.minecraft.init.Blocks.air ? null
                    : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.toModern(block, 0));
            return;
        }
        dataWatcher.updateObject(16, (byte) (Block.getIdFromBlock(block) & 255));
    }

    public Block getCarriedBlock() {
        var e = mcc$enderman();
        if (e != null) {
            var state = e.getCarriedBlock();
            return state == null ? legacyconnector.v1_7_10.net.minecraft.init.Blocks.air : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.legacyBlock(state);
        }
        return Block.getBlockById(dataWatcher.getWatchableObjectByte(16) & 255);
    }

    public void func_146081_a(Block block) {
        setCarriedBlock(block);
    }

    public Block func_146080_bZ() {
        return getCarriedBlock();
    }

    /** The carried block's metadata. */
    public void setCarryingData(int meta) {
        var e = mcc$enderman();
        if (e != null) {
            var state = e.getCarriedBlock();
            if (state != null) {
                e.setCarriedBlock(dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.toModern(
                        dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.legacyBlock(state), meta));
            }
            return;
        }
        dataWatcher.updateObject(17, (byte) (meta & 255));
    }

    public int getCarryingData() {
        var e = mcc$enderman();
        if (e != null) {
            var state = e.getCarriedBlock();
            return state == null ? 0 : dev.modding.legacyconnector.v1_7_10.bridge.BlockBridge.legacyMeta(state);
        }
        return dataWatcher.getWatchableObjectByte(17) & 255;
    }

    /** Whether it is screaming (angry at a player who looked at it). */
    public boolean isScreaming() {
        var e = mcc$enderman();
        if (e != null) return e.isCreepy();
        return dataWatcher.getWatchableObjectByte(18) > 0;
    }

    /** A mod's enderman screams; a modern one screams by its own target logic. */
    public void setScreaming(boolean screaming) {
        if (mcc$enderman() != null) return;
        dataWatcher.updateObject(18, (byte) (screaming ? 1 : 0));
    }
}

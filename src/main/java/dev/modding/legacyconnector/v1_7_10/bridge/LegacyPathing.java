package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.WeakHashMap;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.block.BlockDoor;
import legacyconnector.v1_7_10.net.minecraft.block.BlockFenceGate;
import legacyconnector.v1_7_10.net.minecraft.block.material.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;

/**
 * Mobs and legacy doors, gates and targeting tasks. A mod's door (a {@code BlockDoor}) and fence gate ({@code BlockFenceGate}) get the path types of
 * modern doors and gates, so villagers and zombies walk through and open wooden ones; coremods' answers to "is it a wooden door / a fence gate"
 * ({@link CoremodSitesWorld#WOODEN_DOOR}, {@link CoremodSitesWorld#FENCE_GATE}) count too. Targeting hooks see a legacy targeting task of the mob.
 */
public final class LegacyPathing {
    private LegacyPathing() {
    }

    private static Boolean answer(CoremodSites.Site site, Block block) {
        if (!site.active()) return null;
        Object[] a = site.answer(block);
        return a != null && a[0] instanceof Boolean b ? b : null;
    }

    /** Whether a legacy block counts as a door, and as a wooden one (doors of wood unless a coremod says). */
    static boolean isDoor(Block block) {
        return block instanceof BlockDoor || Boolean.TRUE.equals(answer(CoremodSitesWorld.WOODEN_DOOR, block));
    }

    static boolean isWoodenDoor(Block block) {
        Boolean hooked = answer(CoremodSitesWorld.WOODEN_DOOR, block);
        if (hooked != null) return hooked;
        return block instanceof BlockDoor && block.getMaterial() == Material.wood;
    }

    private static boolean isGate(Block block) {
        return block instanceof BlockFenceGate || Boolean.TRUE.equals(answer(CoremodSitesWorld.FENCE_GATE, block));
    }

    /** Whether the door at a position is open (1.7.10 kept it in the lower half: bit 4; the upper half has bit 8). */
    static boolean doorOpen(BlockGetter level, BlockPos pos, BlockState state) {
        int meta = BlockBridge.legacyMeta(state);
        if ((meta & 8) != 0) meta = BlockBridge.legacyMeta(level.getBlockState(pos.below()));
        return (meta & 4) != 0;
    }

    /** The path type of a legacy door or gate, or null for other blocks. */
    public static BlockPathTypes pathType(Block block, BlockState state, BlockGetter level, BlockPos pos) {
        if (block == null) return null;
        try {
            if (isGate(block)) return BlockFenceGate.isFenceGateOpen(BlockBridge.legacyMeta(state)) ? BlockPathTypes.OPEN : BlockPathTypes.FENCE;
            if (isDoor(block)) {
                if (doorOpen(level, pos, state)) return BlockPathTypes.DOOR_OPEN;
                return isWoodenDoor(block) ? BlockPathTypes.DOOR_WOOD_CLOSED : BlockPathTypes.DOOR_IRON_CLOSED;
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    /** A legacy wooden door at a position (for door-opening goals), or null. */
    public static Block woodenDoorAt(Level level, BlockPos pos) {
        Object b = BlockBridge.legacyBlock(level.getBlockState(pos));
        return b instanceof Block block && isDoor(block) && isWoodenDoor(block) ? block : null;
    }

    /** Opens or closes a legacy door as 1.7.10's door AI did ({@code BlockDoor.func_150014_a}); doors that are not BlockDoors are left alone. */
    public static void setDoorOpen(Level level, BlockPos pos, boolean open) {
        if (BlockBridge.legacyBlock(level.getBlockState(pos)) instanceof BlockDoor door) {
            door.func_150014_a(legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level), pos.getX(), pos.getY(), pos.getZ(), open);
        }
    }

    public static boolean isDoorOpen(Level level, BlockPos pos) {
        return doorOpen(level, pos, level.getBlockState(pos));
    }

    /** A legacy targeting task per modern targeting goal (the hooks read its owner). */
    private static final Map<Object, legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAINearestAttackableTarget> TASKS =
            java.util.Collections.synchronizedMap(new WeakHashMap<>());

    private static legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAINearestAttackableTarget task(Object goal, Mob mob, Class<?> targetType) {
        var cached = TASKS.get(goal);
        if (cached != null) return cached;
        if (!(EntityBridge.wrap(mob) instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityCreature owner)) return null;
        Class<?> legacyType = net.minecraft.world.entity.player.Player.class.isAssignableFrom(targetType)
                ? legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class
                : legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase.class;
        var made = new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAINearestAttackableTarget(owner, legacyType, 10, true);
        TASKS.put(goal, made);
        return made;
    }

    /** {@link CoremodSitesWorld#TARGET_CANDIDATE} and {@link CoremodSitesWorld#TARGET_CHOSEN} for the target a modern goal chose. */
    public static LivingEntity targetChosen(Object goal, Mob mob, Class<?> targetType, LivingEntity target) {
        if (!(mob.level() instanceof ServerLevel sl) || sl.getServer() == null || !sl.getServer().isSameThread()) return target;
        boolean pre = CoremodSitesWorld.TARGET_CANDIDATE.active(), post = CoremodSitesWorld.TARGET_CHOSEN.active();
        if (!pre && !post) return target;
        var task = task(goal, mob, targetType);
        if (task == null) return target;
        Object legacyTarget = target == null ? null : EntityBridge.wrap(target);
        if (pre && legacyTarget != null && CoremodSitesWorld.TARGET_CANDIDATE.modify(0, true, task, legacyTarget) instanceof Boolean ok && !ok) {
            target = null;
            legacyTarget = null;
        }
        if (post) {
            Object r = CoremodSitesWorld.TARGET_CHOSEN.modify(0, legacyTarget, task);
            if (r != legacyTarget) {
                var modern = r instanceof legacyconnector.v1_7_10.net.minecraft.entity.Entity e ? e.mcc$entity : null;
                return modern instanceof LivingEntity l ? l : r == null ? null : target;
            }
        }
        return target;
    }
}

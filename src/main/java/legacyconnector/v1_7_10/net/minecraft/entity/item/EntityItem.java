package legacyconnector.v1_7_10.net.minecraft.entity.item;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.world.entity.item.ItemEntity;

public class EntityItem extends Entity {
    @Deprecated
    public int delayBeforeCanPickup;
    @Deprecated
    public int age;
    @Deprecated
    public int lifespan;
    /** Phantom: render bobbing phase. */
    @Deprecated
    public float hoverStart;
    private float mcc$hover = (float) (Math.random() * Math.PI * 2.0D);

    public EntityItem(World world, double x, double y, double z, ItemStack stack) {
        super(mcc$make(world, x, y, z, ItemStack.mcc$toModern(stack).copy()));
    }

    public EntityItem(World world, double x, double y, double z) {
        super(mcc$make(world, x, y, z, net.minecraft.world.item.ItemStack.EMPTY));
    }

    public EntityItem(World world) {
        this(world, 0, 0, 0);
    }

    /** Mods build detached items for rendering (no world yet): the entity then has no level until it is spawned. */
    private static ItemEntity mcc$make(World world, double x, double y, double z, net.minecraft.world.item.ItemStack stack) {
        if (world == null) {
            ItemEntity e;
            try {
                e = new ItemEntity(net.minecraft.world.entity.EntityType.ITEM, null);
            } catch (Throwable t) {
                // a mixin of another mod dereferences the level in the Entity constructor (Data Anchor): build it against a level that
                // exists (constructing never adds it to that level), so it still holds its item for the mod's renderer
                var level = mcc$anyLevel();
                if (level != null) {
                    try {
                        return new ItemEntity(level, x, y, z, stack);
                    } catch (Throwable ignored) {
                        // fall through to the bare allocation
                    }
                }
                // no level yet (renderers built during client start): allocate without the constructor
                try {
                    var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                    f.setAccessible(true);
                    return (ItemEntity) ((sun.misc.Unsafe) f.get(null)).allocateInstance(ItemEntity.class);
                } catch (Throwable t2) {
                    throw new RuntimeException(t);
                }
            }
            e.setPos(x, y, z);
            e.setItem(stack);
            return e;
        }
        // the level as an object only (entity construction; a generator's region view is allowed), and no draw from the level's random,
        // which throws when a generation thread shares it with the server thread
        return dev.modding.legacyconnector.core.worldgen.GenerationSafe.itemEntity(world.mcc$levelObject(), x, y, z, stack);
    }

    /** The client's level on a client, else the server's overworld; null before either exists. */
    private static net.minecraft.world.level.Level mcc$anyLevel() {
        try {
            if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
                if (ClientLevelAccess.get() instanceof net.minecraft.world.level.Level level) return level;
            }
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            return server == null ? null : server.overworld();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Isolated so a dedicated server never loads client classes; typed Object so verifying it needs no client class either. */
    private static final class ClientLevelAccess {
        static Object get() {
            return net.minecraft.client.Minecraft.getInstance().level;
        }
    }

    public EntityItem(ItemEntity modern) {
        super(modern);
    }

    private boolean mcc$ticking;

    /** Run the mod's override; a nested tick from super.onUpdate() is vanilla physics. */
    public final boolean mcc$tickDrop() {
        if (mcc$ticking) return false;
        mcc$ticking = true;
        try {
            onUpdate();
            return true;
        } finally {
            mcc$ticking = false;
        }
    }

    @Override
    public void onUpdate() {
        if (mcc$ticking) mcc$item().tick();
        else super.onUpdate();
    }

    /** Backing item entity for a subclass hosted as a mod entity (no modern item entity behind it). */
    private ItemEntity mcc$detached;

    public ItemEntity mcc$item() {
        if (mcc$entity instanceof ItemEntity ie) return ie;
        if (mcc$detached == null) {
            mcc$detached = new ItemEntity(net.minecraft.world.entity.EntityType.ITEM, null);
            mcc$detached.setItem(net.minecraft.world.item.ItemStack.EMPTY);
        }
        return mcc$detached;
    }

    public static int mcc$get$delayBeforeCanPickup(EntityItem e) {
        return e.mcc$item().hasPickUpDelay() ? 10 : 0;
    }

    public static void mcc$set$delayBeforeCanPickup(EntityItem e, int v) {
        e.mcc$item().setPickUpDelay(v);
    }

    /** Whether legacy code set {@code hoverStart} (the modern item's own bob phase is final, so the value is kept here). */
    private boolean mcc$hoverSet;

    public static float mcc$get$hoverStart(EntityItem e) {
        if (e.mcc$hoverSet) return e.mcc$hover;
        return e.mcc$entity instanceof ItemEntity ie ? ie.bobOffs : e.mcc$hover;
    }

    /**
     * Witchery's placed items (pentacle, athame on an altar) are drawn from a new EntityItem each frame with {@code hoverStart = 0}
     * for a fixed angle; the write was dropped, so each frame drew them at the new item's random angle and they span wildly.
     */
    public static void mcc$set$hoverStart(EntityItem e, float v) {
        e.mcc$hover = v;
        e.mcc$hoverSet = true;
    }

    public static int mcc$get$age(EntityItem e) {
        return e.mcc$item().getAge();
    }

    public static void mcc$set$age(EntityItem e, int v) {
        // mods age an item to keep it (age = -32768) or to expire it; the modern age is private
        if (e.mcc$entity instanceof ItemEntity ie) dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(ie, v);
    }

    /** The modern item entity's own (NeoForge) lifespan: the despawn age the tick compares against. */
    public static int mcc$get$lifespan(EntityItem e) {
        return e.mcc$item().lifespan;
    }

    /** Mods set custom lifespans on their item entities (Item.getEntityLifespan or a direct write); the modern tick reads this field. */
    public static void mcc$set$lifespan(EntityItem e, int v) {
        e.mcc$item().lifespan = v;
    }

    public ItemStack getEntityItem() {
        ItemStack stack;
        try {
            stack = ItemStack.mcc$wrap(mcc$item().getItem());
        } catch (NullPointerException npe) {
            stack = null; // allocated without its constructor (see mcc$make): no data holder
        }
        // 1.7.10 answered an item entity without an item with a stone stack (mods' item entities spawned bare: Botania's
        // thrown items, AE2's growing crystals, and every mob that looks at them)
        if (stack == null && !(mcc$entity instanceof ItemEntity)) {
            return new ItemStack(legacyconnector.v1_7_10.net.minecraft.init.Blocks.stone);
        }
        // a modern item entity whose stack emptied (picked up or merged, removed at the end of the tick) is still in the
        // entity lists; in 1.7.10 it kept its item with size 0, so loops over item entities never got null (Aether's
        // world tick threw every tick); a detached empty stack keeps them safe and changes nothing
        if (stack == null) return new ItemStack(legacyconnector.v1_7_10.net.minecraft.init.Blocks.stone, 0);
        return stack;
    }

    public void setEntityItemStack(ItemStack stack) {
        try {
            mcc$item().setItem(ItemStack.mcc$toModern(stack));
        } catch (NullPointerException npe) {
            // allocated without its constructor (see mcc$make)
        }
    }

    /** The name of the player who threw it (Thaumcraft's pech marks the items it trades away). */
    public String getThrower() {
        var t = mcc$item().getOwner();
        return t == null ? mcc$thrower : t.getName().getString();
    }

    private String mcc$thrower;

    /** Records who threw it; an online player becomes the modern item's thrower too. */
    public void setThrower(String name) {
        this.mcc$thrower = name;
        var server = mcc$server();
        var player = name == null || server == null ? null : server.getPlayerList().getPlayerByName(name);
        if (player != null) mcc$item().setThrower(player.getUUID());
    }

    /** The player the item is reserved for, by name (1.7.10 compared names; the modern item keeps the player's id). */
    private String mcc$owner;

    public String getOwner() {
        if (mcc$owner != null) return mcc$owner;
        java.util.UUID target = null;
        try {
            var f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.entity.item.ItemEntity.class, "target");
            f.setAccessible(true);
            target = (java.util.UUID) f.get(mcc$item());
        } catch (ReflectiveOperationException ignored) {
        }
        if (target == null) return null;
        var server = mcc$server();
        var player = server == null ? null : server.getPlayerList().getPlayer(target);
        return player != null ? player.getGameProfile().getName() : net.minecraftforge.common.UsernameCache.getLastKnownUsername(target);
    }

    /**
     * Reserves the item for one player: only they can pick it up (1.7.10 also let anyone take it in its last ten seconds).
     * The name is resolved to an online player, else to a name the server has seen before; an unknown name reserves nothing.
     */
    public void setOwner(String name) {
        this.mcc$owner = name;
        mcc$item().setTarget(name == null ? null : mcc$uuidOf(name));
    }

    private net.minecraft.server.MinecraftServer mcc$server() {
        var level = mcc$item().level();
        return level == null ? null : level.getServer();
    }

    private java.util.UUID mcc$uuidOf(String name) {
        var server = mcc$server();
        if (server == null) return null;
        var online = server.getPlayerList().getPlayerByName(name);
        if (online != null) return online.getUUID();
        for (var e : net.minecraftforge.common.UsernameCache.getMap().entrySet()) {
            if (name.equalsIgnoreCase(e.getValue())) return e.getKey();
        }
        return null;
    }

    public void setAgeToCreativeDespawnTime() {
        mcc$item().setExtendedLifetime();
    }

    public boolean combineItems(EntityItem other) {
        return false;
    }

    // Members125 batch 1

    /** Phantom field {@code EntityItem.item} of 1.2.5 (the stack the entity carries; 1.3 hid it behind {@code getEntityItem}). */
    public static ItemStack mcc$get$mcc125$item(EntityItem e) {
        return e.getEntityItem();
    }

    public static void mcc$set$mcc125$item(EntityItem e, ItemStack stack) {
        e.setEntityItemStack(stack);
    }
}

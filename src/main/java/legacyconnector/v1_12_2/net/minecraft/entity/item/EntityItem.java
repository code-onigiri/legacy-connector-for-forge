package legacyconnector.v1_12_2.net.minecraft.entity.item;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.world.entity.item.ItemEntity;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_12_2.entity.LiveStacks1122;

/**
 * A dropped item: a view of a modern item entity (an exact EntityItem a mod constructs is a new modern item entity). Its stack is live:
 * {@code entityItem.getItem().shrink(1)} changes the item on the ground. A mod's subclass is a hosted entity of its own: it falls, merges,
 * expires and is picked up by 1.12.2's rules here, and its stack travels to clients as vanilla's synced {@link #ITEM} value.
 */
public class EntityItem extends Entity {
    /** Vanilla's item key: the modern item entity's stack. */
    public static final legacyconnector.v1_12_2.net.minecraft.network.datasync.DataParameter<ItemStack> ITEM = dev.modding.legacyconnector.v1_12_2.entity.VanillaDataKey1122.of(6, legacyconnector.v1_12_2.net.minecraft.network.datasync.DataSerializers.ITEM_STACK, EntityItem.class, ItemEntity.class, ItemStack.EMPTY,
            e -> e.mcc$item() == null ? ItemStack.EMPTY : Stacks1122.view(e.mcc$item().getItem()),
            (e, v) -> {
                if (e.mcc$item() != null) e.mcc$item().setItem(Stacks1122.toModern(v));
            });

    @Deprecated
    public float hoverStart;
    @Deprecated
    public int age;
    @Deprecated
    public int lifespan;
    @Deprecated
    public int pickupDelay;
    private int mcc$localHealth = 5;
    private float mcc$localHover = (float) (Math.random() * Math.PI * 2.0D);
    private int mcc$localAge;
    private int mcc$localPickupDelay;
    private int mcc$localLifespan = 6000;
    private String mcc$thrower;
    private String mcc$owner;

    public EntityItem(World world, double x, double y, double z) {
        super(world);
        setSize(0.25F, 0.25F);
        setPosition(x, y, z);
        mcc$set$rotationYaw(this, (float) (Math.random() * 360.0D));
        if (mcc$entity == null) {
            mcc$set$motionX(this, Math.random() * 0.20000000298023224D - 0.10000000149011612D);
            mcc$set$motionY(this, 0.20000000298023224D);
            mcc$set$motionZ(this, Math.random() * 0.20000000298023224D - 0.10000000149011612D);
        } else {
            mcc$entity.setDeltaMovement(Math.random() * 0.2D - 0.1D, 0.2D, Math.random() * 0.2D - 0.1D);
        }
    }

    public EntityItem(World world, double x, double y, double z, ItemStack stack) {
        this(world, x, y, z);
        setItem(stack);
    }

    public EntityItem(World world) {
        super(world);
        setSize(0.25F, 0.25F);
        setItem(ItemStack.EMPTY);
    }

    public EntityItem(ItemEntity modern) {
        super(modern);
    }

    private ItemEntity mcc$item() {
        return mcc$entity instanceof ItemEntity i ? i : null;
    }

    // ------------------------------------------------------------------ phantom fields

    public static float mcc$get$hoverStart(EntityItem e) {
        var i = e.mcc$item();
        return i != null ? i.bobOffs : e.mcc$localHover;
    }

    /** The bob offset the item's spin and bobbing start from (a random one per item entity; mods set 0 for items they show standing still). */
    public static void mcc$set$hoverStart(EntityItem e, float v) {
        var i = e.mcc$item();
        if (i != null) i.bobOffs = v;
        else e.mcc$localHover = v;
    }

    public static int mcc$get$age(EntityItem e) {
        var i = e.mcc$item();
        return i != null ? i.getAge() : e.mcc$localAge;
    }

    public static void mcc$set$age(EntityItem e, int v) {
        var i = e.mcc$item();
        if (i != null) dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(i, v);
        else e.mcc$localAge = v;
    }

    public static int mcc$get$lifespan(EntityItem e) {
        var i = e.mcc$item();
        return i != null ? i.lifespan : e.mcc$localLifespan;
    }

    public static void mcc$set$lifespan(EntityItem e, int v) {
        var i = e.mcc$item();
        if (i != null) i.lifespan = v;
        e.mcc$localLifespan = v;
    }

    public static int mcc$get$pickupDelay(EntityItem e) {
        var i = e.mcc$item();
        return i != null ? dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.pickupDelay(i) : e.mcc$localPickupDelay;
    }

    public static void mcc$set$pickupDelay(EntityItem e, int v) {
        e.setPickupDelay(v);
    }

    // ------------------------------------------------------------------ the stack

    public ItemStack getItem() {
        var i = mcc$item();
        if (i == null) {
            ItemStack local = dataManager.get(ITEM);
            return local == null ? ItemStack.EMPTY : local;
        }
        return LiveStacks1122.view(i, "item", new LiveStacks1122.Slot() {
            @Override
            public net.minecraft.world.item.ItemStack get() {
                return i.getItem();
            }

            @Override
            public void set(net.minecraft.world.item.ItemStack stack) {
                i.setItem(stack);
            }
        });
    }

    // Vanilla keeps an empty stack until the entity ticks; constructors and mods can fill it before spawning.
    public void setItem(ItemStack stack) {
        var i = mcc$item();
        if (i == null) {
            dataManager.set(ITEM, stack == null ? ItemStack.EMPTY : stack);
            dataManager.setDirty(ITEM); // also for a stack changed in place (its count)
            return;
        }
        LiveStacks1122.put(i, "item", new LiveStacks1122.Slot() {
            @Override
            public net.minecraft.world.item.ItemStack get() {
                return i.getItem();
            }

            @Override
            public void set(net.minecraft.world.item.ItemStack s) {
                i.setItem(s);
            }
        }, stack == null ? ItemStack.EMPTY : stack);
    }

    // ------------------------------------------------------------------ pickup, despawn, owners

    public void setDefaultPickupDelay() {
        setPickupDelay(10);
    }

    public void setNoPickupDelay() {
        setPickupDelay(0);
    }

    /** Merges with the item entities around (the modern merge). */
    public void searchForOtherItemsNearby() {
        var i = mcc$item();
        if (i != null) {
            dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.mergeWithNeighbours(i);
            return;
        }
        World world = mcc$get$world(this);
        if (world == null || mcc$entity == null) return;
        for (Object o : world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(0.5D, 0.0D, 0.5D))) combineItems((EntityItem) o);
    }

    /**
     * Merges this item entity into {@code other} when both are alive, can be picked up, hold the same item and tag and the sum fits one stack
     * (the smaller stack always goes into the larger one). Returns whether this entity was merged away.
     */
    public boolean combineItems(EntityItem other) {
        var a = mcc$item();
        var b = other == null ? null : other.mcc$item();
        if (other != null && other != this && (a == null || b == null)) return mcc$combineHosted(other);
        if (a == null || b == null || a == b || !a.isAlive() || !b.isAlive()) return false;
        int delayA = mcc$get$pickupDelay(this), delayB = mcc$get$pickupDelay(other);
        int ageA = mcc$get$age(this), ageB = mcc$get$age(other);
        if (delayA == 32767 || delayB == 32767 || ageA == -32768 || ageB == -32768) return false;
        var stackA = a.getItem();
        var stackB = b.getItem();
        if (!net.minecraft.world.item.ItemStack.isSameItemSameTags(stackA, stackB)) return false;
        if (stackB.getCount() < stackA.getCount()) return other.combineItems(this);
        if (stackB.getCount() + stackA.getCount() > stackB.getMaxStackSize()) return false;
        var merged = stackB.copy();
        merged.grow(stackA.getCount());
        b.setItem(merged);
        b.setPickUpDelay(Math.max(delayB, delayA));
        dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(b, Math.min(ageB, ageA));
        a.discard();
        return true;
    }

    /** 1.12.2's merge for a mod's item entity: the smaller stack goes into the larger one. */
    private boolean mcc$combineHosted(EntityItem other) {
        if (!other.isEntityAlive() || !isEntityAlive()) return false;
        ItemStack mine = getItem(), theirs = other.getItem();
        int delayA = mcc$get$pickupDelay(this), delayB = mcc$get$pickupDelay(other), ageA = mcc$get$age(this), ageB = mcc$get$age(other);
        if (delayA == 32767 || delayB == 32767 || ageA == -32768 || ageB == -32768 || mine.isEmpty() || theirs.isEmpty()) return false;
        if (!net.minecraft.world.item.ItemStack.isSameItemSameTags(Stacks1122.toModern(mine), Stacks1122.toModern(theirs))) return false;
        if (theirs.getCount() < mine.getCount()) return other.combineItems(this);
        if (theirs.getCount() + mine.getCount() > theirs.getMaxStackSize()) return false;
        ItemStack merged = theirs.copy();
        merged.grow(mine.getCount());
        other.setPickupDelay(Math.max(delayB, delayA));
        mcc$set$age(other, Math.min(ageB, ageA));
        other.setItem(merged);
        setDead();
        return true;
    }

    /** A display-only item: never picked up, and gone on its next tick. */
    public void makeFakeItem() {
        setInfinitePickupDelay();
        var i = mcc$item();
        if (i != null) dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(i, i.lifespan - 1);
        else mcc$localAge = getItem().getItem().getEntityLifespan(getItem(), mcc$get$world(this)) - 1;
    }

    public void setInfinitePickupDelay() {
        setPickupDelay(32767);
    }

    public void setPickupDelay(int ticks) {
        var i = mcc$item();
        if (i != null) i.setPickUpDelay(ticks);
        else mcc$localPickupDelay = ticks;
    }

    public boolean cannotPickup() {
        return mcc$get$pickupDelay(this) > 0;
    }

    public void setNoDespawn() {
        var i = mcc$item();
        if (i != null) i.setUnlimitedLifetime();
        else mcc$localAge = -6000;
    }

    public void setAgeToCreativeDespawnTime() {
        var i = mcc$item();
        if (i != null) dev.modding.legacyconnector.v1_12_2.entity.ItemEntityAccess1122.setAge(i, 4800);
        else mcc$localAge = 4800;
    }

    public int getAge() {
        return mcc$get$age(this);
    }

    public String getOwner() {
        return mcc$owner;
    }

    public void setOwner(String owner) {
        mcc$owner = owner;
        var i = mcc$item();
        var id = owner == null ? null : mcc$uuidOf(i, owner);
        if (i != null) i.setTarget(id);
    }

    public String getThrower() {
        var i = mcc$item();
        if (i != null && i.getOwner() != null) {
            var owner = i.getOwner();
            return owner instanceof net.minecraft.world.entity.player.Player p ? p.getGameProfile().getName() : owner.getUUID().toString();
        }
        return mcc$thrower;
    }

    public void setThrower(String thrower) {
        mcc$thrower = thrower;
        var i = mcc$item();
        var id = thrower == null ? null : mcc$uuidOf(i, thrower);
        var player = i == null || id == null ? null : i.level().getPlayerByUUID(id);
        if (player != null) i.setThrower(player.getUUID());
    }

    private static java.util.UUID mcc$uuidOf(ItemEntity i, String name) {
        if (i != null) {
            for (var p : i.level().players()) if (p.getGameProfile().getName().equals(name)) return p.getUUID();
        }
        try {
            return java.util.UUID.fromString(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean attackEntityFrom(legacyconnector.v1_12_2.net.minecraft.util.DamageSource source, float amount) {
        if (mcc$item() != null || !mcc$hosted()) return super.attackEntityFrom(source, amount);
        if (mcc$entity.level().isClientSide() || mcc$get$isDead(this) || source == null || isEntityInvulnerable(source)) return false;
        if (!getItem().isEmpty() && getItem().getItem() == legacyconnector.v1_12_2.net.minecraft.init.Items.NETHER_STAR && source.isExplosion()) return false;
        markVelocityChanged();
        mcc$localHealth = (int) (mcc$localHealth - amount);
        if (mcc$localHealth <= 0) setDead();
        return false;
    }

    @Override
    protected void entityInit() {
        dataManager.register(ITEM, ItemStack.EMPTY);
    }

    @Override
    protected boolean canTriggerWalking() {
        return false;
    }

    // ------------------------------------------------------------------ a mod's subclass: 1.12.2's item entity

    @Override
    public void onUpdate() {
        if (!mcc$hosted() || mcc$item() != null) {
            super.onUpdate();
            return;
        }
        boolean client = mcc$entity.level().isClientSide();
        ItemStack stack = getItem();
        if (stack.isEmpty()) {
            // the client may tick before the first synced values arrive
            if (client) super.onUpdate();
            else setDead();
            return;
        }
        if (stack.getItem().onEntityItemUpdate(this)) return;
        super.onUpdate();
        if (mcc$localPickupDelay > 0 && mcc$localPickupDelay != 32767) --mcc$localPickupDelay;
        double x0 = mcc$x(), y0 = mcc$y(), z0 = mcc$z();
        mcc$set$prevPosX(this, x0);
        mcc$set$prevPosY(this, y0);
        mcc$set$prevPosZ(this, z0);
        double mx = mcc$get$motionX(this), my = mcc$get$motionY(this), mz = mcc$get$motionZ(this);
        if (!hasNoGravity()) mcc$set$motionY(this, my - 0.03999999910593033D);
        var box = mcc$entity.getBoundingBox();
        mcc$set$noClip(this, !client && pushOutOfBlocks(x0, (box.minY + box.maxY) / 2.0D, z0));
        move(legacyconnector.v1_12_2.net.minecraft.entity.MoverType.SELF, mcc$get$motionX(this), mcc$get$motionY(this), mcc$get$motionZ(this));
        World world = mcc$get$world(this);
        boolean moved = (int) x0 != (int) mcc$x() || (int) y0 != (int) mcc$y() || (int) z0 != (int) mcc$z();
        if (moved || mcc$get$ticksExisted(this) % 25 == 0) {
            if (mcc$entity.level().getFluidState(mcc$entity.blockPosition()).is(net.minecraft.tags.FluidTags.LAVA)) {
                mcc$set$motionY(this, 0.20000000298023224D);
                mcc$set$motionX(this, (rand.nextFloat() - rand.nextFloat()) * 0.2F);
                mcc$set$motionZ(this, (rand.nextFloat() - rand.nextFloat()) * 0.2F);
                playSound(legacyconnector.v1_12_2.net.minecraft.init.SoundEvents.ENTITY_GENERIC_BURN, 0.4F, 2.0F + rand.nextFloat() * 0.4F);
            }
            if (!client) searchForOtherItemsNearby();
        }
        if (mcc$get$isDead(this)) return;
        float f = 0.98F;
        if (mcc$get$onGround(this)) {
            var below = new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(mcc$x(), mcc$entity.getBoundingBox().minY - 1.0D, mcc$z());
            var under = world.getBlockState(below);
            f = under.getBlock().getSlipperiness(under, world, below, this) * 0.98F;
        }
        mcc$set$motionX(this, mcc$get$motionX(this) * f);
        mcc$set$motionY(this, mcc$get$motionY(this) * 0.9800000190734863D);
        mcc$set$motionZ(this, mcc$get$motionZ(this) * f);
        if (mcc$get$onGround(this)) mcc$set$motionY(this, mcc$get$motionY(this) * -0.5D);
        if (mcc$localAge != -32768) ++mcc$localAge;
        handleWaterMovement();
        if (client) return;
        double dx = mcc$get$motionX(this) - mx, dy = mcc$get$motionY(this) - my, dz = mcc$get$motionZ(this) - mz;
        if (dx * dx + dy * dy + dz * dz > 0.01D) mcc$set$isAirBorne(this, true);
        stack = getItem();
        if (mcc$localAge >= mcc$localLifespan) {
            int extra = legacyconnector.v1_12_2.net.minecraftforge.event.ForgeEventFactory.onItemExpire(this, stack);
            if (extra < 0) setDead();
            else mcc$localLifespan += extra;
        }
        if (stack.isEmpty()) setDead();
    }

    @Override
    public void onCollideWithPlayer(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player) {
        var item = mcc$item();
        if (item != null) {
            if (item.isRemoved()) return;
            getItem(); // flush legacy edits before vanilla checks the stack
            item.playerTouch(player.mcc$player());
            if (!item.isRemoved()) getItem(); // propagate partial pickup back to the caller's stack
            return;
        }
        if (!mcc$hosted()) {
            super.onCollideWithPlayer(player);
            return;
        }
        if (mcc$entity.level().isClientSide() || mcc$localPickupDelay > 0 || mcc$get$isDead(this)) return;
        ItemStack stack = getItem();
        int before = stack.getCount();
        int hook = legacyconnector.v1_12_2.net.minecraftforge.event.ForgeEventFactory.onItemPickup(this, player);
        if (hook < 0) return;
        ItemStack clone = stack.copy();
        if (mcc$owner != null && mcc$localLifespan - mcc$localAge > 200 && !mcc$owner.equals(player.getName())) return;
        if (hook != 1 && before > 0 && !legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.mcc$get$inventory(player).addItemStackToInventory(stack) && clone.getCount() <= getItem().getCount()) return;
        clone.setCount(clone.getCount() - getItem().getCount());
        legacyconnector.v1_12_2.net.minecraftforge.fml.common.FMLCommonHandler.instance().firePlayerItemPickupEvent(player, this, clone);
        if (stack.isEmpty()) {
            player.onItemPickup(this, before);
            setDead();
        } else if (stack.getCount() != before) {
            setItem(stack); // sends the new count
        }
    }

    @Override
    public String getName() {
        if (hasCustomName()) return getCustomNameTag();
        ItemStack s = getItem();
        return s.isEmpty() ? "item" : "item." + s.getTranslationKey();
    }

    @Override
    public boolean canBeAttackedWithItem() {
        return false;
    }

    protected void dealFireDamage(int amount) {
        attackEntityFrom(legacyconnector.v1_12_2.net.minecraft.util.DamageSource.IN_FIRE, amount);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        if (mcc$item() != null) return;
        if (tag.hasKey("Health")) mcc$localHealth = tag.getShort("Health");
        mcc$localAge = tag.getShort("Age");
        if (tag.hasKey("PickupDelay")) mcc$localPickupDelay = tag.getShort("PickupDelay");
        if (tag.hasKey("Lifespan")) mcc$localLifespan = tag.getInteger("Lifespan");
        if (tag.hasKey("Owner", 8)) mcc$owner = tag.getString("Owner");
        if (tag.hasKey("Thrower", 8)) mcc$thrower = tag.getString("Thrower");
        setItem(new ItemStack(tag.getCompoundTag("Item")));
        if (getItem().isEmpty()) setDead();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        // also for a view of a modern item: mods copy an item into their own entity through this tag
        tag.setShort("Health", (short) mcc$localHealth);
        tag.setShort("Age", (short) mcc$get$age(this));
        tag.setShort("PickupDelay", (short) mcc$get$pickupDelay(this));
        tag.setInteger("Lifespan", mcc$get$lifespan(this));
        if (mcc$item() == null) {
            if (mcc$thrower != null) tag.setString("Thrower", mcc$thrower);
            if (mcc$owner != null) tag.setString("Owner", mcc$owner);
        }
        ItemStack stack = getItem();
        if (!stack.isEmpty()) tag.setTag("Item", stack.writeToNBT(new NBTTagCompound()));
    }

    /** The modern stack (for bridges handing it to modern code). */
    public net.minecraft.world.item.ItemStack mcc$modernStack() {
        var i = mcc$item();
        return i != null ? i.getItem() : Stacks1122.toModern(getItem());
    }
}

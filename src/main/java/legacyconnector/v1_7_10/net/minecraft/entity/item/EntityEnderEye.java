package legacyconnector.v1_7_10.net.minecraft.entity.item;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/**
 * 1.7.10's thrown eye of ender, as 1.7.10 ran it: it flies toward {@link #moveTowards} (at most 12 blocks ahead, 8 up), and after 80
 * ticks shatters or drops back as an item. Mods subclass it for their own eyes (they call {@code super.onUpdate()} and set the target
 * fields themselves); the subclass is hosted like any legacy entity.
 */
public class EntityEnderEye extends Entity {
    public int field_70226_a;
    /** The point the eye flies to. Private in 1.7.10; mods reach them through access transformers. */
    public double targetX;
    public double targetY;
    public double targetZ;
    public int despawnTimer;
    /** True: drops back as an item after its flight; false: shatters (1 in 5). */
    public boolean shatterOrDrop;

    public EntityEnderEye(World world) {
        super(world);
        setSize(0.25F, 0.25F);
    }

    public EntityEnderEye(World world, double x, double y, double z) {
        super(world);
        despawnTimer = 0;
        setSize(0.25F, 0.25F);
        setPosition(x, y, z);
    }

    @Override
    protected void entityInit() {
    }

    @Override
    public boolean isInRangeToRenderDist(double distanceSq) {
        double d = 0.25D * 4.0D * 64.0D;
        return distanceSq < d * d;
    }

    /** Aims the eye at a point: one 12-block hop toward it (8 blocks up) when farther than 12 blocks, else the point itself. */
    public void moveTowards(double x, int y, double z) {
        double dx = x - mcc$get$posX(this);
        double dz = z - mcc$get$posZ(this);
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (dist > 12.0F) {
            targetX = mcc$get$posX(this) + dx / dist * 12.0D;
            targetZ = mcc$get$posZ(this) + dz / dist * 12.0D;
            targetY = mcc$get$posY(this) + 8.0D;
        } else {
            targetX = x;
            targetY = y;
            targetZ = z;
        }
        despawnTimer = 0;
        shatterOrDrop = rand.nextInt(5) > 0;
    }

    @Override
    public void onUpdate() {
        double x = mcc$get$posX(this), y = mcc$get$posY(this), z = mcc$get$posZ(this);
        mcc$set$lastTickPosX(this, x);
        mcc$set$lastTickPosY(this, y);
        mcc$set$lastTickPosZ(this, z);
        super.onUpdate();
        double mx = mcc$get$motionX(this), my = mcc$get$motionY(this), mz = mcc$get$motionZ(this);
        x = mcc$get$posX(this) + mx;
        y = mcc$get$posY(this) + my;
        z = mcc$get$posZ(this) + mz;
        mcc$set$posX(this, x);
        mcc$set$posY(this, y);
        mcc$set$posZ(this, z);

        float horizontal = (float) Math.sqrt(mx * mx + mz * mz);
        float yaw = (float) (Math.atan2(mx, mz) * 180.0D / Math.PI);
        float pitch = (float) (Math.atan2(my, horizontal) * 180.0D / Math.PI);
        float prevPitch = mcc$get$prevRotationPitch(this), prevYaw = mcc$get$prevRotationYaw(this);
        while (pitch - prevPitch < -180.0F) prevPitch -= 360.0F;
        while (pitch - prevPitch >= 180.0F) prevPitch += 360.0F;
        while (yaw - prevYaw < -180.0F) prevYaw -= 360.0F;
        while (yaw - prevYaw >= 180.0F) prevYaw += 360.0F;
        mcc$set$prevRotationPitch(this, prevPitch);
        mcc$set$prevRotationYaw(this, prevYaw);
        mcc$set$rotationPitch(this, prevPitch + (pitch - prevPitch) * 0.2F);
        mcc$set$rotationYaw(this, prevYaw + (yaw - prevYaw) * 0.2F);

        World world = mcc$world();
        boolean remote = world == null || world.isRemote;
        if (!remote) {
            double dx = targetX - x;
            double dz = targetZ - z;
            float toTarget = (float) Math.sqrt(dx * dx + dz * dz);
            float angle = (float) Math.atan2(dz, dx);
            double speed = horizontal + (toTarget - horizontal) * 0.0025D;
            if (toTarget < 1.0F) {
                speed *= 0.8D;
                my *= 0.8D;
            }
            mx = Math.cos(angle) * speed;
            mz = Math.sin(angle) * speed;
            my += (y < targetY ? 1.0D - my : -1.0D - my) * 0.014999999664723873D;
            mcc$set$motionX(this, mx);
            mcc$set$motionY(this, my);
            mcc$set$motionZ(this, mz);
        }

        if (world != null) {
            float f = 0.25F;
            if (isInWater()) {
                for (int i = 0; i < 4; i++) {
                    world.spawnParticle("bubble", x - mx * f, y - my * f, z - mz * f, mx, my, mz);
                }
            } else {
                world.spawnParticle("portal", x - mx * f + rand.nextDouble() * 0.6D - 0.3D, y - my * f - 0.5D,
                        z - mz * f + rand.nextDouble() * 0.6D - 0.3D, mx, my, mz);
            }
        }

        if (!remote) {
            setPosition(x, y, z);
            if (++despawnTimer > 80) {
                setDead();
                if (shatterOrDrop) {
                    world.spawnEntityInWorld(new EntityItem(world, x, y, z, new ItemStack(Items.ender_eye)));
                } else {
                    world.playAuxSFX(2003, (int) Math.round(x), (int) Math.round(y), (int) Math.round(z), 0);
                }
            }
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
    }

    @Override
    public float getShadowSize() {
        return 0.0F;
    }

    @Override
    public float getBrightness(float partial) {
        return 1.0F;
    }

    @Override
    public int getBrightnessForRender(float partial) {
        return 15728880;
    }

    @Override
    public boolean canAttackWithItem() {
        return false;
    }
}

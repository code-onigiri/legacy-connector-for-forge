package legacyconnector.v1_7_10.net.minecraft.entity.projectile;

import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** The ghast fireball: explodes where it lands with {@link #field_92057_e} strength. */
public class EntityLargeFireball extends EntityFireball {
    public int field_92057_e = 1;

    public EntityLargeFireball(World world) {
        super(world);
    }

    public EntityLargeFireball(World world, EntityLivingBase shooter, double ax, double ay, double az) {
        super(world, shooter, ax, ay, az);
    }

    public EntityLargeFireball(World world, double x, double y, double z, double ax, double ay, double az) {
        super(world, x, y, z, ax, ay, az);
    }

    @Override
    protected void onImpact(MovingObjectPosition position) {
        if (!mcc$world().isRemote) {
            if (position != null && position.entityHit != null) {
                position.entityHit.attackEntityFrom(legacyconnector.v1_7_10.net.minecraft.util.DamageSource.causeFireballDamage(this, shootingEntity), 6.0F);
            }
            mcc$world().newExplosion(null, mcc$get$posX(this), mcc$get$posY(this), mcc$get$posZ(this), field_92057_e, true,
                    mcc$world().getGameRules().getGameRuleBooleanValue("mobGriefing"));
            setDead();
        }
    }

    @Override
    public void writeEntityToNBT(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("ExplosionPower", field_92057_e);
    }

    @Override
    public void readEntityFromNBT(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("ExplosionPower", 99)) field_92057_e = tag.getInteger("ExplosionPower");
    }
}

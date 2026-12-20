package legacyconnector.v1_7_10.net.minecraft.entity.projectile;

import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** The small fireball of blazes and fire charges: sets fire to where it lands. */
public class EntitySmallFireball extends EntityFireball {
    public EntitySmallFireball(World world) {
        super(world);
        setSize(0.3125F, 0.3125F);
    }

    public EntitySmallFireball(World world, EntityLivingBase shooter, double ax, double ay, double az) {
        super(world, shooter, ax, ay, az);
        setSize(0.3125F, 0.3125F);
    }

    public EntitySmallFireball(World world, double x, double y, double z, double ax, double ay, double az) {
        super(world, x, y, z, ax, ay, az);
        setSize(0.3125F, 0.3125F);
    }

    @Override
    protected void onImpact(MovingObjectPosition position) {
        if (mcc$world().isRemote) return;
        if (position.entityHit != null) {
            if (!position.entityHit.isImmuneToFire()
                    && position.entityHit.attackEntityFrom(legacyconnector.v1_7_10.net.minecraft.util.DamageSource.causeFireballDamage(this, shootingEntity), 5.0F)) {
                position.entityHit.setFire(5);
            }
        } else {
            int x = position.blockX, y = position.blockY, z = position.blockZ;
            switch (position.sideHit) {
                case 0 -> --y;
                case 1 -> ++y;
                case 2 -> --z;
                case 3 -> ++z;
                case 4 -> --x;
                case 5 -> ++x;
                default -> { }
            }
            if (mcc$world().isAirBlock(x, y, z)) mcc$world().setBlock(x, y, z, legacyconnector.v1_7_10.net.minecraft.init.Blocks.fire);
        }
        setDead();
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean attackEntityFrom(legacyconnector.v1_7_10.net.minecraft.util.DamageSource source, float amount) {
        return false;
    }
}

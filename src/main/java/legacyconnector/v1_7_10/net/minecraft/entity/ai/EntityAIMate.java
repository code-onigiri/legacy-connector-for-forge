package legacyconnector.v1_7_10.net.minecraft.entity.ai;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityAgeable;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityXPOrb;
import legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityAnimal;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/**
 * 1.7.10 breeding: an animal in love walks to a nearby mate of its own class that is in love too and, after 60 ticks together, the mod's
 * {@code createChild} supplies the baby. Native animals breed through the modern game; this drives mod animals (and their createChild/canMateWith).
 */
public class EntityAIMate extends EntityAIBase {
    private final EntityAnimal theAnimal;
    private final World theWorld;
    private EntityAnimal targetMate;
    private int spawnBabyDelay;
    private final double moveSpeed;

    /** 1.5.2 form: the owner is an EntityLiving, speeds are floats. */
    public EntityAIMate(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityAnimal a, float speed) {
        this(a, (double) speed);
    }

    public EntityAIMate(EntityAnimal animal, double speed) {
        this.theAnimal = animal;
        this.theWorld = animal.mcc$world();
        this.moveSpeed = speed;
        setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        if (!theAnimal.isInLove()) return false;
        targetMate = getNearbyMate();
        return targetMate != null;
    }

    @Override
    public boolean continueExecuting() {
        return targetMate.isEntityAlive() && targetMate.isInLove() && spawnBabyDelay < 60;
    }

    @Override
    public void resetTask() {
        targetMate = null;
        spawnBabyDelay = 0;
    }

    @Override
    public void updateTask() {
        theAnimal.getLookHelper().setLookPositionWithEntity(targetMate, 10.0F, theAnimal.getVerticalFaceSpeed());
        theAnimal.getNavigator().tryMoveToEntityLiving(targetMate, moveSpeed);
        ++spawnBabyDelay;
        if (spawnBabyDelay == 60) spawnBaby();
    }

    private EntityAnimal getNearbyMate() {
        List<?> list = theWorld.getEntitiesWithinAABB(theAnimal.getClass(), legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$boundingBox(theAnimal).expand(8.0D, 8.0D, 8.0D));
        double best = Double.MAX_VALUE;
        EntityAnimal found = null;
        for (Object o : list) {
            if (!(o instanceof EntityAnimal other) || !theAnimal.canMateWith(other)) continue;
            double d = theAnimal.getDistanceSqToEntity(other);
            if (d < best) {
                best = d;
                found = other;
            }
        }
        return found;
    }

    private void spawnBaby() {
        EntityAgeable child = theAnimal.createChild(targetMate);
        if (child == null) return;
        EntityPlayer cause = theAnimal.func_146083_cb();
        if (cause == null && targetMate.func_146083_cb() != null) cause = targetMate.func_146083_cb();
        theAnimal.setGrowingAge(6000);
        targetMate.setGrowingAge(6000);
        theAnimal.resetInLove();
        targetMate.resetInLove();
        child.setGrowingAge(-24000);
        child.setLocationAndAngles(theAnimal.mcc$x(), theAnimal.mcc$y(), theAnimal.mcc$z(), 0.0F, 0.0F);
        theWorld.spawnEntityInWorld(child);
        theWorld.setEntityState(theAnimal, (byte) 18);
        if (theWorld.getGameRules().getGameRuleBooleanValue("doMobLoot")) {
            theWorld.spawnEntityInWorld(new EntityXPOrb(theWorld, theAnimal.mcc$x(), theAnimal.mcc$y(), theAnimal.mcc$z(), theAnimal.rand.nextInt(7) + 1));
        }
    }
}

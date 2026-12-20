package legacyconnector.v1_7_10.net.minecraft.entity.ai;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityAnimal;

/** A baby animal follows the nearest adult of its own class. */
public class EntityAIFollowParent extends EntityAIBase {
    private final EntityAnimal childAnimal;
    private EntityAnimal parentAnimal;
    private final double moveSpeed;
    private int delayCounter;

    /** 1.5.2 form: the owner is an EntityLiving, speeds are floats. */
    public EntityAIFollowParent(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityAnimal a, float speed) {
        this(a, (double) speed);
    }

    public EntityAIFollowParent(EntityAnimal animal, double speed) {
        this.childAnimal = animal;
        this.moveSpeed = speed;
    }

    @Override
    public boolean shouldExecute() {
        if (childAnimal.getGrowingAge() >= 0 || childAnimal.mcc$world() == null) return false;
        List<?> list = childAnimal.mcc$world().getEntitiesWithinAABB(childAnimal.getClass(),
                legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$boundingBox(childAnimal).expand(8.0D, 4.0D, 8.0D));
        EntityAnimal best = null;
        double bestDist = Double.MAX_VALUE;
        for (Object o : list) {
            if (!(o instanceof EntityAnimal a) || a.getGrowingAge() < 0) continue;
            double d = childAnimal.getDistanceSqToEntity(a);
            if (d < bestDist) {
                bestDist = d;
                best = a;
            }
        }
        if (best == null || bestDist < 9.0D) return false;
        parentAnimal = best;
        return true;
    }

    @Override
    public boolean continueExecuting() {
        if (childAnimal.getGrowingAge() >= 0 || !parentAnimal.isEntityAlive()) return false;
        double d = childAnimal.getDistanceSqToEntity(parentAnimal);
        return d >= 9.0D && d <= 256.0D;
    }

    @Override
    public void startExecuting() {
        delayCounter = 0;
    }

    @Override
    public void resetTask() {
        parentAnimal = null;
    }

    @Override
    public void updateTask() {
        if (--delayCounter > 0) return;
        delayCounter = 10;
        childAnimal.getNavigator().tryMoveToEntityLiving(parentAnimal, moveSpeed);
    }
}

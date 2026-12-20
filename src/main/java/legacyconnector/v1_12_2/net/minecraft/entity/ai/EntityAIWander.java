package legacyconnector.v1_12_2.net.minecraft.entity.ai;

/** Walks to random spots now and then (the modern random stroll goal). */
public class EntityAIWander extends GoalTask1122 {
    protected final legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature entity;
    protected double speed;
    protected int executionChance;
    /** The target of the last stroll 1.12's goal computed (kept for subclasses that read them; the modern goal picks its own). */
    protected double x;
    protected double y;
    protected double z;

    public EntityAIWander(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed) {
        this(creature, speed, 120);
    }

    public EntityAIWander(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed, int chance) {
        this(creature, speed, chance, new Stroll(speed, chance));
    }

    private EntityAIWander(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed, int chance, Stroll stroll) {
        this(creature, speed, chance, pathfinder(stroll::make));
        stroll.task = this;
    }

    /**
     * The modern stroll goal, picking its targets with this task's {@code getPosition} when a mod subclass overrides it (a fish's
     * wander picks water, a flyer's wander points in the air); the vanilla goal's own random position otherwise.
     */
    private static final class Stroll {
        private final double speed;
        private final int chance;
        private EntityAIWander task;

        Stroll(double speed, int chance) {
            this.speed = speed;
            this.chance = chance;
        }

        net.minecraft.world.entity.ai.goal.Goal make(net.minecraft.world.entity.PathfinderMob mob) {
            return new net.minecraft.world.entity.ai.goal.RandomStrollGoal(mob, speed, chance) {
                @Override
                protected net.minecraft.world.phys.Vec3 getPosition() {
                    EntityAIWander t = task;
                    if (t != null && dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.overrides(t.getClass(), "getPosition")) {
                        try {
                            var v = t.getPosition();
                            if (v == null) return null;
                            t.x = v.x;
                            t.y = v.y;
                            t.z = v.z;
                            return new net.minecraft.world.phys.Vec3(v.x, v.y, v.z);
                        } catch (RuntimeException | LinkageError e) {
                            dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.failed(t.getClass(), "getPosition", e);
                        }
                    }
                    return super.getPosition();
                }
            };
        }
    }

    protected EntityAIWander(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed, int chance,
            java.util.function.Function<net.minecraft.world.entity.Mob, net.minecraft.world.entity.ai.goal.Goal> goal) {
        super(creature, 1, goal);
        this.entity = creature;
        this.speed = speed;
        this.executionChance = chance;
    }

    public void makeUpdate() {
    }

    public void setExecutionChance(int chance) {
        this.executionChance = chance;
    }

    protected legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d getPosition() {
        return RandomPositionGenerator.findRandomTarget(entity, 10, 7);
    }

}

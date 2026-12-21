package legacyconnector.v1_12_2.net.minecraft.entity.ai;

/** Runs from nearby entities of a class (the modern avoid goal, filtered by the legacy class). */
public class EntityAIAvoidEntity extends GoalTask1122 {
    protected legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature entity;
    protected Class<?> classToAvoid;
    protected legacyconnector.v1_12_2.net.minecraft.entity.Entity closestLivingEntity;

    public EntityAIAvoidEntity(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, Class<?> classToAvoid, float avoidDistance, double farSpeed, double nearSpeed) {
        this(creature, classToAvoid, e -> true, avoidDistance, farSpeed, nearSpeed);
    }

    public EntityAIAvoidEntity(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, Class<?> classToAvoid, com.google.common.base.Predicate<?> selector, float avoidDistance,
            double farSpeed, double nearSpeed) {
        this(creature, new ClassFilter(classToAvoid), selector, avoidDistance, farSpeed, nearSpeed);
    }

    private EntityAIAvoidEntity(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, ClassFilter filter, com.google.common.base.Predicate<?> selector,
            float avoidDistance, double farSpeed, double nearSpeed) {
        super(creature, 1, pathfinder(m -> new net.minecraft.world.entity.ai.goal.AvoidEntityGoal<>(m, net.minecraft.world.entity.LivingEntity.class,
                filter.and(mcc$test(selector)), avoidDistance, farSpeed, nearSpeed,
                net.minecraft.world.entity.EntitySelector.NO_CREATIVE_OR_SPECTATOR::test)));
        this.entity = creature;
        this.classToAvoid = filter.cls;
        this.mcc$filter = filter;
    }

    private final ClassFilter mcc$filter;

    /** The class the task runs from, as the field holds it now (mods change it by reflection). */
    public final Class<?> mcc$classToAvoid() {
        return classToAvoid;
    }

    /** The legacy class filter of the modern goal; follows {@code classToAvoid} when a mod changes the field. */
    private static final class ClassFilter implements java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> {
        Class<?> cls;
        java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> test;

        ClassFilter(Class<?> cls) {
            set(cls);
        }

        void set(Class<?> cls) {
            this.cls = cls;
            this.test = legacyClass(cls);
        }

        @Override
        public boolean test(net.minecraft.world.entity.LivingEntity e) {
            return test.test(e);
        }
    }

    private void mcc$followField() {
        if (mcc$filter.cls != classToAvoid) mcc$filter.set(classToAvoid);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> mcc$test(com.google.common.base.Predicate selector) {
        if (selector == null) return e -> true;
        return e -> {
            try {
                return selector.apply(dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(e));
            } catch (RuntimeException | LinkageError ex) {
                return false;
            }
        };
    }


    private static final java.lang.reflect.Field TO_AVOID = toAvoidField();

    private static java.lang.reflect.Field toAvoidField() {
        try {
            var f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.entity.ai.goal.AvoidEntityGoal.class, "toAvoid");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** 1.12.2's task keeps the entity it runs from in {@code closestLivingEntity}; mod subclasses read it in shouldContinueExecuting and updateTask. */
    private void mcc$syncClosest() {
        var g = mcc$goal();
        if (g == null || TO_AVOID == null) return;
        try {
            Object m = TO_AVOID.get(g);
            closestLivingEntity = m instanceof net.minecraft.world.entity.Entity e
                    ? dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(e) : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            // leave the previous value
        }
    }

    @Override
    public boolean shouldExecute() {
        mcc$followField();
        boolean r = super.shouldExecute();
        mcc$syncClosest();
        return r;
    }

    @Override
    public boolean shouldContinueExecuting() {
        mcc$followField();
        mcc$syncClosest();
        return super.shouldContinueExecuting();
    }

    @Override
    public void resetTask() {
        super.resetTask();
        closestLivingEntity = null;
    }
}

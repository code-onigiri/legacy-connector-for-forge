package dev.modding.legacyconnector.compat.tinkers;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MOD-SPECIFIC (Tinkers' Construct 1.12.2 add-ons on 1.7.10's): an arrow, bolt or thrown weapon of 1.7.10 as the 1.12.2 projectile an add-on's traits expect. The
 * view is the original's own entity class over the same game entity, with the ammunition and the bow in its {@code tinkerProjectile}, so
 * {@code IProjectileTrait}s and event handlers that look for an {@code EntityProjectileBase} find one. The 1.7.10 entity flies and hits by its own code, also
 * when a trait asks the view to ({@link #fly}); the loader's {@code TinkersProjectileHooks1710} calls in here where 1.12.2's calls its traits. A projectile
 * without such a trait gets no view.
 */
public final class Projectiles1122On1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Tinkers1122On1710");
    private static final String API = "legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.";
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private static volatile boolean installed;
    private static Class<?> base;
    private static Constructor<?> arrow, bolt;
    private static Field handler, returnStack;
    private static Method setAmmo, setLauncher, setPower, projectileTraits, dealDamage, updateInAir, getGravity, getSlowdown;
    /** 1.12.2's and 1.7.10's {@code EntityArrow} fields the traits read: whether it is stuck, and for how many ticks it has flown. */
    private static Field stuck, flown, stuck1710, flown1710;

    /** The hooks of {@code IProjectileTrait}; {@code afterHit} is also the name of a tool trait's hook with as many parameters. */
    private static final Map<String, Method> TRAIT = new ConcurrentHashMap<>();

    private Projectiles1122On1710() {}

    private static Method dealer(Class<?> projectile) {
        for (Method m : projectile.getMethods()) if (m.getName().equals("dealDamage") && m.getParameterCount() == 4 && m.getReturnType() == boolean.class) return m;
        throw new IllegalStateException("no dealDamage in " + projectile.getName());
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Method own(Class<?> type, String name) throws NoSuchMethodException {
        Method m = type.getDeclaredMethod(name);
        m.setAccessible(true);
        return m;
    }

    static void install(ClassLoader loader) throws ReflectiveOperationException {
        var stack = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class;
        var world = legacyconnector.v1_12_2.net.minecraft.world.World.class;
        base = Class.forName(API + "library.entity.EntityProjectileBase", true, loader);
        var flight = Map.of("updateInAir", "fly", "getGravity", "gravity", "getSlowdown", "slowdown");
        arrow = ToolModClasses1710.subclass("Arrow1710", Class.forName(API + "tools.common.entity.EntityArrow", true, loader), Projectiles1122On1710.class, flight, world);
        bolt = ToolModClasses1710.subclass("Bolt1710", Class.forName(API + "tools.common.entity.EntityBolt", true, loader), Projectiles1122On1710.class, flight, world);
        var arrows = legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityArrow.class;
        var arrows1710 = legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.class;
        stuck = field(arrows, "inGround");
        flown = field(arrows, "ticksInAir");
        stuck1710 = field(arrows1710, "inGround");
        flown1710 = field(arrows1710, "ticksInAir");
        handler = base.getField("tinkerProjectile");
        setAmmo = handler.getType().getMethod("setItemStack", stack);
        setLauncher = handler.getType().getMethod("setLaunchingStack", stack);
        setPower = handler.getType().getMethod("setPower", float.class);
        projectileTraits = handler.getType().getMethod("getProjectileTraits");
        Class<?> own = Class.forName("tconstruct.library.entity.ProjectileBase", true, loader);
        returnStack = own.getField("returnStack");
        dealDamage = dealer(own);
        updateInAir = own(own, "updateInAir");
        getGravity = own(own, "getGravity");
        getSlowdown = own(own, "getSlowdown");
        Class<?> trait = Class.forName(API + "library.traits.IProjectileTrait", true, loader);
        for (Method m : trait.getDeclaredMethods()) TRAIT.put(m.getName(), m);
        installed = true;
    }

    /** What a trait is asked with: the 1.12.2 projectile and the traits its ammunition has. */
    private record Shot(Object projectile, List<?> traits, Traits1122On1710.Held ammo) {}

    /** The 1.12.2 view of a 1.7.10 projectile; null when neither its ammunition nor {@code launcher} has a 1.12.2 trait and it has no view yet. */
    private static Shot shot(Entity projectile, ItemStack launcher) {
        if (!installed || projectile.mcc$entity() == null) return null;
        try {
            var modern = projectile.mcc$entity();
            var held = Traits1122On1710.held((ItemStack) returnStack.get(projectile));
            Object view = EntityBridge1122.existing(modern);
            if (!base.isInstance(view)) {
                var bow = Traits1122On1710.held(launcher);
                if (held == null && bow == null) return null;
                Constructor<?> make = projectile.getClass().getSimpleName().contains("Bolt") ? bolt : arrow;
                var world = WorldBridge1122.wrap(modern.level());
                view = EntityBridge1122.construct(modern, () -> make.newInstance(world));
                EntityBridge1122.bind((legacyconnector.v1_12_2.net.minecraft.entity.Entity) view, modern);
                if (view instanceof legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityArrow a && shooter(projectile) != null)
                    legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityArrow.mcc$set$shootingEntity(a, Traits1122On1710.living(shooter(projectile)));
                Object data = handler.get(view);
                if (held != null) setAmmo.invoke(data, held.tool());
                if (bow != null) setLauncher.invoke(data, bow.tool());
                else if (launcher != null) setLauncher.invoke(data, Stacks1122.view(launcher.mcc$modern())); // a bow without traits, or the weapon thrown
                else if (held != null) setLauncher.invoke(data, held.tool());
                setPower.invoke(data, 1F);
            }
            return new Shot(view, (List<?>) projectileTraits.invoke(handler.get(view)), held);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("view", e);
            return null;
        }
    }

    private static void tell(Object trait, String hook, Object... args) {
        try {
            TRAIT.get(hook).invoke(trait, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof VirtualMachineError fatal) throw fatal;
            fail(trait.getClass().getName() + "." + hook, e);
        } catch (IllegalAccessException | RuntimeException e) {
            fail(trait.getClass().getName() + "." + hook, e);
        }
    }

    /** All traits of a shot, with the flight's state in the view before and what they made of it in the 1.7.10 projectile after. */
    private static void each(Shot shot, Entity projectile, String hook, Object... args) {
        if (shot.traits().isEmpty()) return;
        try {
            stuck.setBoolean(shot.projectile(), stuck1710.getBoolean(projectile));
            flown.setInt(shot.projectile(), flown1710.getInt(projectile));
            for (Object trait : shot.traits()) tell(trait, hook, args);
            if (hook.equals("onProjectileUpdate")) flown1710.setInt(projectile, flown.getInt(shot.projectile()));
        } catch (IllegalAccessException e) {
            fail(hook, e);
        }
        Stacks1122.flushViews();
    }

    private static Object world(Entity projectile) {
        return WorldBridge1122.wrap(projectile.mcc$entity().level());
    }

    private static legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase shooter(Entity projectile) {
        return projectile instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow a
                && legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.mcc$get$shootingEntity(a) instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase l ? l : null;
    }

    // ------------------------------------------------------------------ calls in ProjectileBase

    /** End of the constructor a shot uses: {@code IProjectileTrait.onLaunch}, on the server like in 1.12.2. */
    public static void launched(Entity projectile) {
        if (!installed || projectile.mcc$entity() == null || projectile.mcc$entity().level().isClientSide()) return;
        var by = shooter(projectile);
        Shot shot = shot(projectile, by == null ? null : by.getHeldItem());
        if (shot == null || by == null) return;
        each(shot, projectile, "onLaunch", shot.projectile(), world(projectile), Traits1122On1710.living(by));
    }

    /** Start of each tick: {@code IProjectileTrait.onProjectileUpdate}. */
    public static void update(Entity projectile) {
        Shot shot = shot(projectile, null);
        if (shot == null || shot.ammo() == null) return;
        each(shot, projectile, "onProjectileUpdate", shot.projectile(), world(projectile), shot.ammo().tool());
    }

    /** After a tick's flight, slowed by {@code slowdown} (20 times as much in water, as 1.7.10's does): {@code IProjectileTrait.onMovement}. */
    public static void moved(Entity projectile, double slowdown) {
        Shot shot = shot(projectile, null);
        if (shot == null || shot.traits().isEmpty()) return;
        var modern = projectile.mcc$entity();
        double left = 1.0 - (modern.isInWater() ? 20.0 : 1.0) * slowdown;
        // 1.7.10 has no arrow without gravity, so what it took off is given back to one a trait made
        if (modern.isNoGravity()) modern.setDeltaMovement(modern.getDeltaMovement().add(0, number(getGravity, projectile), 0));
        each(shot, projectile, "onMovement", shot.projectile(), world(projectile), left);
    }

    /** The hit: the ammunition's traits as for a tool in the hand, then {@code IProjectileTrait.afterHit}. The damage is dealt by 1.7.10's own code. */
    public static boolean hit(Entity projectile, float amount, Object ammo, NBTTagCompound tags, Entity target) {
        var by = shooter(projectile);
        Shot shot = shot(projectile, by == null ? null : by.getHeldItem());
        if (shot == null) return deal(projectile, amount, ammo, tags, target);
        var motion = projectile.mcc$entity().getDeltaMovement();
        boolean critical = projectile instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow a && a.getIsCritical();
        var victim = Traits1122On1710.living(target);
        var attacker = Traits1122On1710.living(by);
        if (!critical && shot.ammo() != null && victim != null && attacker != null) {
            for (Object trait : shot.ammo().traits()) critical |= Boolean.TRUE.equals(LegacyTraits1122.call(trait, trait.getClass().getName(), "isCriticalHit", 3, shot.ammo().tool(), attacker, victim));
            if (critical) amount *= 1.5F; // 1.7.10 adds to an arrow's critical hits itself
        }
        // 1.7.10 calls a hit whose damage all goes through armour (most bolts') no hit and lets it bounce off; for the traits it is one
        boolean[] own = new boolean[1];
        var living = target.mcc$entity() instanceof net.minecraft.world.entity.LivingEntity l ? l : null;
        boolean hit = Traits1122On1710.attack(target, amount, shot.ammo(), by, critical, damage -> {
            float health = living == null ? 0 : living.getHealth();
            own[0] = deal(projectile, damage, ammo, tags, target);
            return own[0] || living != null && living.getHealth() < health;
        });
        if (hit && target.mcc$entity() != null && shot.ammo() != null) {
            double speed = Math.sqrt(motion.lengthSqr());
            each(shot, projectile, "afterHit", shot.projectile(), world(projectile), shot.ammo().tool(), attacker, EntityBridge1122.wrap(target.mcc$entity()), speed);
        }
        return own[0];
    }

    // ------------------------------------------------------------------ the view's own flight

    private static Entity original(Object view) {
        var modern = ((legacyconnector.v1_12_2.net.minecraft.entity.Entity) view).mcc$entity;
        return modern == null ? null : dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(modern);
    }

    /** {@code updateInAir} of the view: a trait that flies the arrow several times a tick moves the real one. */
    public static void fly(Object view) {
        Entity projectile = original(view);
        if (projectile == null) return;
        try {
            updateInAir.invoke(projectile);
            stuck.setBoolean(view, stuck1710.getBoolean(projectile));
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof Error x) throw x;
            fail("flight", e);
        } catch (IllegalAccessException e) {
            fail("flight", e);
        }
    }

    public static double gravity(Object view) {
        return number(getGravity, original(view));
    }

    public static double slowdown(Object view) {
        return number(getSlowdown, original(view));
    }

    private static double number(Method m, Entity projectile) {
        try {
            return projectile == null ? 0 : (double) m.invoke(projectile);
        } catch (ReflectiveOperationException e) {
            fail(m.getName(), e);
            return 0;
        }
    }

    private static boolean deal(Entity projectile, float amount, Object ammo, NBTTagCompound tags, Entity target) {
        try {
            if (dealDamage == null) dealDamage = dealer(projectile.getClass());
            return (boolean) dealDamage.invoke(projectile, amount, ammo, tags, target);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error x) throw x;
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void fail(String what, Throwable e) {
        if (FAILED.add(what)) LOG.warn("1.12.2 traits on a 1.7.10 projectile failed ({}; logged once)", what, e.getCause() == null ? e : e.getCause());
    }
}

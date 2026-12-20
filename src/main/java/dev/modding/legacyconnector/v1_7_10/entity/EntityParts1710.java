package dev.modding.legacyconnector.v1_7_10.entity;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.boss.EntityDragonPart;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;

/**
 * Multi-part mobs of 1.7.10 mods: a body segment or hit box is an entity of its own (a hosted legacy entity, not a modern
 * {@code PartEntity}) that points at the mob it belongs to. Tooltips and name plates of overlay mods (Jade) should show the mob,
 * like they do for a modern part; this resolves such a part to its parent. The parent is found through the vanilla part class
 * ({@code EntityDragonPart.entityDragonObj}) or a public no-argument getter of the part named like "the base/parent/host".
 */
public final class EntityParts1710 {
    private static final Pattern PARENT_GETTER = Pattern.compile("get(Base|Parent|Host|Master|Main|Body|Boss|Root|Head|Owner)(Entity|Mob|Creature|Object)?");
    private static final Map<Class<?>, Method> GETTERS = new ConcurrentHashMap<>();
    private static final Method NONE;

    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private EntityParts1710() {
    }

    /** The mob a legacy part entity belongs to, or null when {@code modern} is not a part. */
    public static net.minecraft.world.entity.Entity parentOf(net.minecraft.world.entity.Entity modern) {
        if (modern == null || modern instanceof net.minecraft.world.entity.LivingEntity || modern instanceof net.minecraft.world.entity.player.Player) return null;
        try {
            Entity legacy = EntityBridge.wrap(modern);
            if (legacy == null || legacy instanceof EntityLivingBase) return null;
            Object parent = null;
            if (legacy instanceof EntityDragonPart part) {
                parent = part.entityDragonObj;
            } else {
                Method m = GETTERS.computeIfAbsent(legacy.getClass(), EntityParts1710::findGetter);
                if (m != NONE) parent = m.invoke(legacy);
            }
            if (parent instanceof Entity e && e != legacy && e.mcc$entity != null && e.mcc$entity != modern) return e.mcc$entity;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // not a part, or the getter needs state the part lacks: show the entity itself
        }
        return null;
    }

    private static Method findGetter(Class<?> type) {
        for (Class<?> c = type; c != null && c != Entity.class && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getParameterCount() != 0 || java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        || !Entity.class.isAssignableFrom(m.getReturnType()) || !PARENT_GETTER.matcher(m.getName()).matches()) continue;
                try {
                    m.setAccessible(true);
                    return m;
                } catch (RuntimeException e) {
                    // inaccessible: next candidate
                }
            }
        }
        return NONE;
    }
}

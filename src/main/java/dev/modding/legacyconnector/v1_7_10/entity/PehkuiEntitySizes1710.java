package dev.modding.legacyconnector.v1_7_10.entity;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;

/**
 * Loaded reflectively by {@link EntitySizes1710} only when the optional Pehkui mod is present.
 * Invokes Pehkui via reflection so no compile-time Pehkui jar is required on Forge 1.20.1.
 */
public final class PehkuiEntitySizes1710 {
    private static final Set<Entity> EXPLICIT_EYE = Collections.newSetFromMap(
            new com.google.common.collect.MapMaker().weakKeys().<Entity, Boolean>makeMap());

    private static final Object HITBOX_WIDTH;
    private static final Object HITBOX_HEIGHT;
    private static final Object MODEL_WIDTH;
    private static final Object MODEL_HEIGHT;
    private static final Object EYE_HEIGHT;
    private static final Method GET_SCALE_DATA;
    private static final Method GET_TARGET_SCALE;
    private static final Method GET_SCALE;
    private static final Method SET_PERSISTENCE;
    private static final Method SET_SCALE_TICK_DELAY;
    private static final Method SET_SCALE;
    private static final Method SET_TARGET_SCALE;

    static {
        Object hw = null, hh = null, mw = null, mh = null, eh = null;
        Method gsd = null, gts = null, gs = null, sp = null, std = null, ss = null, sts = null;
        try {
            Class<?> scaleTypes = Class.forName("virtuoel.pehkui.api.ScaleTypes");
            Class<?> scaleType = Class.forName("virtuoel.pehkui.api.ScaleType");
            Class<?> scaleData = Class.forName("virtuoel.pehkui.api.ScaleData");
            hw = scaleTypes.getField("HITBOX_WIDTH").get(null);
            hh = scaleTypes.getField("HITBOX_HEIGHT").get(null);
            mw = scaleTypes.getField("MODEL_WIDTH").get(null);
            mh = scaleTypes.getField("MODEL_HEIGHT").get(null);
            eh = scaleTypes.getField("EYE_HEIGHT").get(null);
            gsd = scaleType.getMethod("getScaleData", Entity.class);
            gts = scaleData.getMethod("getTargetScale");
            gs = scaleData.getMethod("getScale");
            sp = scaleData.getMethod("setPersistence", Boolean.class);
            std = scaleData.getMethod("setScaleTickDelay", int.class);
            ss = scaleData.getMethod("setScale", float.class);
            sts = scaleData.getMethod("setTargetScale", float.class);
        } catch (Throwable ignored) {
            // Pehkui not present or incompatible version
        }
        HITBOX_WIDTH = hw;
        HITBOX_HEIGHT = hh;
        MODEL_WIDTH = mw;
        MODEL_HEIGHT = mh;
        EYE_HEIGHT = eh;
        GET_SCALE_DATA = gsd;
        GET_TARGET_SCALE = gts;
        GET_SCALE = gs;
        SET_PERSISTENCE = sp;
        SET_SCALE_TICK_DELAY = std;
        SET_SCALE = ss;
        SET_TARGET_SCALE = sts;
    }

    private PehkuiEntitySizes1710() {}

    public static void setSize(Entity entity, float width, float height) {
        if (GET_SCALE_DATA == null) return;
        EntityDimensions own = entity.getType().getDimensions();
        if (own.width <= 0 || own.height <= 0) return;
        float h = height / own.height;
        float w = width / own.width;
        set(HITBOX_WIDTH, entity, w);
        set(HITBOX_HEIGHT, entity, h);
        boolean uniform = Math.abs(w - h) <= 0.02F * Math.max(w, h);
        set(MODEL_WIDTH, entity, uniform ? w : 1.0F);
        set(MODEL_HEIGHT, entity, uniform ? h : 1.0F);
        if (!EXPLICIT_EYE.contains(entity)) set(EYE_HEIGHT, entity, h);
    }

    public static void setEyeHeight(Entity entity, float eye) {
        if (GET_SCALE_DATA == null) return;
        float own = entity.getType().getDimensions().height * 0.85F;
        if (own <= 0) return;
        float scale = eye / own;
        if (Math.abs(scale - 1.0F) < 1.0E-4F) EXPLICIT_EYE.remove(entity);
        else EXPLICIT_EYE.add(entity);
        set(EYE_HEIGHT, entity, scale);
    }

    private static void set(Object type, Entity entity, float value) {
        if (type == null || GET_SCALE_DATA == null) return;
        if (Math.abs(value - 1.0F) < 1.0E-4F) value = 1.0F;
        try {
            Object data = GET_SCALE_DATA.invoke(type, entity);
            if (data == null) return;
            float target = (Float) GET_TARGET_SCALE.invoke(data);
            float current = (Float) GET_SCALE.invoke(data);
            if (Math.abs(target - value) < 1.0E-5F && Math.abs(current - value) < 1.0E-5F) return;
            SET_PERSISTENCE.invoke(data, Boolean.FALSE);
            SET_SCALE_TICK_DELAY.invoke(data, 0);
            SET_SCALE.invoke(data, value);
            SET_TARGET_SCALE.invoke(data, value);
        } catch (Throwable ignored) {
        }
    }
}

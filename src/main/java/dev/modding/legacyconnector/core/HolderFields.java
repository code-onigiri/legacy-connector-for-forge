package dev.modding.legacyconnector.core;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/** Which fields an {@code @ObjectHolder} on a class fills, the same in Forge 1.7.10 and 1.12.2 ({@code ObjectHolderRegistry.scanClassForFields}). */
public final class HolderFields {
    private HolderFields() {}

    /**
     * The public static finals of the class, inherited ones included, without those that carry the annotation themselves (their own name counts).
     * A mod's ordinary static holds what the mod put there, also when another of its items is registered under the field's name.
     */
    public static List<Field> ofClass(Class<?> owner, Class<? extends Annotation> holder) {
        List<Field> fields = new ArrayList<>();
        for (Field f : owner.getFields()) {
            int mods = f.getModifiers();
            if (Modifier.isStatic(mods) && Modifier.isFinal(mods) && !f.isAnnotationPresent(holder)) fields.add(f);
        }
        return fields;
    }
}

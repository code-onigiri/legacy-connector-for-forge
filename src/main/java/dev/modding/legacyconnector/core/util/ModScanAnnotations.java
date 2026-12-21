package dev.modding.legacyconnector.core.util;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraftforge.fml.loading.moddiscovery.ModAnnotation;

/**
 * Shared converter from Forge 1.20.1 mod scan annotation values ({@link ModAnnotation.EnumHolder})
 * to legacy 1.7.10 and 1.12.2 FML {@code ModAnnotation.EnumHolder} instances.
 */
public final class ModScanAnnotations {
    private record EnumAccessors(Method desc, Method value) {}

    private static final ClassValue<EnumAccessors> FALLBACK_ACCESSORS = new ClassValue<>() {
        @Override
        protected EnumAccessors computeValue(Class<?> type) {
            try {
                return new EnumAccessors(type.getMethod("getDesc"), type.getMethod("getValue"));
            } catch (NoSuchMethodException e) {
                try {
                    return new EnumAccessors(type.getMethod("desc"), type.getMethod("value"));
                } catch (NoSuchMethodException e2) {
                    return null;
                }
            }
        }
    };

    private ModScanAnnotations() {}

    public static Map<String, Object> convert(Map<String, Object> data, BiFunction<String, String, ?> enumHolderFactory) {
        if (data == null || data.isEmpty()) return new HashMap<>();
        Map<String, Object> out = new HashMap<>(data.size());
        for (Map.Entry<String, Object> e : data.entrySet()) {
            out.put(e.getKey(), convertValue(e.getValue(), enumHolderFactory));
        }
        return out;
    }

    private static Object convertValue(Object v, BiFunction<String, String, ?> enumHolderFactory) {
        if (v instanceof ModAnnotation.EnumHolder eh) {
            return enumHolderFactory.apply(eh.getDesc(), eh.getValue());
        }
        if (v != null && v.getClass().getName().endsWith("$EnumHolder")) {
            EnumAccessors acc = FALLBACK_ACCESSORS.get(v.getClass());
            if (acc != null) {
                try {
                    String desc = (String) acc.desc().invoke(v);
                    String val = (String) acc.value().invoke(v);
                    return enumHolderFactory.apply(desc, val);
                } catch (ReflectiveOperationException ignored) {
                }
            }
        }
        if (v instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            for (Object o : list) {
                out.add(convertValue(o, enumHolderFactory));
            }
            return out;
        }
        return v;
    }
}

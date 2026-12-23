package dev.modding.legacyconnector.core;

/**
 * Which argument values Java reflection accepts for a parameter list ({@code Constructor.newInstance}, {@code Method.invoke}): references by
 * type, primitives by unboxing followed by a widening conversion (an {@code Integer} for a {@code float} parameter). Legacy code that finds a
 * constructor or method by its values relies on it.
 */
public final class ReflectiveArguments {
    /** The answer of {@link #distance} for values the parameters cannot take. */
    public static final int NO_MATCH = -1;

    private ReflectiveArguments() {}

    /**
     * How far the values are from the parameters: 0 when every primitive is given as its own box, more the further values are widened,
     * {@link #NO_MATCH} when a call would be refused. Of several candidates the one with the smallest distance fits best.
     */
    public static int distance(Class<?>[] types, Object[] values) {
        if (types.length != values.length) return NO_MATCH;
        int sum = 0;
        for (int i = 0; i < types.length; i++) {
            Object v = values[i];
            if (!types[i].isPrimitive()) {
                if (v != null && !types[i].isInstance(v)) return NO_MATCH;
                continue;
            }
            int d = v == null ? NO_MATCH : widening(v.getClass(), types[i]);
            if (d < 0) return NO_MATCH;
            sum += d;
        }
        return sum;
    }

    /** The steps from a box class to a primitive type (JLS 5.1.2), 0 for its own, {@link #NO_MATCH} when it does not convert. */
    public static int widening(Class<?> box, Class<?> primitive) {
        if (box == Boolean.class || primitive == boolean.class) return box == Boolean.class && primitive == boolean.class ? 0 : NO_MATCH;
        if (box == Character.class) return primitive == char.class ? 0 : rank(primitive) >= 3 ? rank(primitive) - 2 : NO_MATCH;
        int from = box == Byte.class ? 1 : box == Short.class ? 2 : box == Integer.class ? 3 : box == Long.class ? 4 : box == Float.class ? 5
                : box == Double.class ? 6 : 99;
        int to = rank(primitive);
        return to >= from ? to - from : NO_MATCH;
    }

    /** The place of a numeric primitive in the widening order; 0 for {@code char} (nothing widens to it) and {@code void}. */
    private static int rank(Class<?> primitive) {
        return primitive == byte.class ? 1 : primitive == short.class ? 2 : primitive == int.class ? 3 : primitive == long.class ? 4
                : primitive == float.class ? 5 : primitive == double.class ? 6 : 0;
    }
}

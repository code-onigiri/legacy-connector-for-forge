package dev.modding.legacyconnector.core.crossversion;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Parameter lists that name the same things in a different shape: Minecraft 1.8 put a position's {@code x, y, z} into one {@code BlockPos}, a
 * block and its metadata into one {@code IBlockState}, and a side number into {@code EnumFacing}. An API that kept its methods across that change
 * ({@code getEntry(World, int, int, int, EntityPlayer, ItemStack)} and {@code getEntry(World, BlockPos, EntityPlayer, ItemStack)}) is called
 * through here by the other version's code, in either direction. Plain parameters go through {@link CrossVersion#convert}.
 * <p>
 * The loader decides with the same rules which methods fit ({@code transform/CrossShape}); keep the two in step.
 */
final class CrossFold {
    enum Step {
        /** One argument, converted. */
        ONE(1, 1),
        /** A position to three ints. */
        SPLIT_POS(1, 3),
        /** Three ints to a position. */
        JOIN_POS(3, 1),
        /** A block state to its block and metadata. */
        SPLIT_STATE(1, 2),
        /** A block and its metadata to a block state. */
        JOIN_STATE(2, 1),
        /** A facing to its side number. */
        SIDE_TO_INT(1, 1),
        /** A side number to a facing. */
        INT_TO_SIDE(1, 1),
        /** A trailing stack or hand only the newer version passes. */
        DROP(1, 0),
        /** The same, missing: an empty stack or the main hand. */
        FILL(0, 1);

        final int takes, gives;

        Step(int takes, int gives) {
            this.takes = takes;
            this.gives = gives;
        }
    }

    private static final MethodHandle RUN;
    static {
        try {
            RUN = MethodHandles.lookup().findStatic(CrossFold.class, "run",
                    MethodType.methodType(Object.class, MethodHandle.class, Step[].class, Class[].class, int.class, Object[].class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private CrossFold() {}

    private static boolean kind(Class<?> c, String name) {
        CrossVersion.Kind k = c.isPrimitive() || c.isArray() ? null : CrossVersion.kindOf(c);
        return k != null && k.name().equals(name);
    }

    /** The steps that turn a {@code from} argument list into a {@code to} one, or null when they do not name the same things. */
    static List<Step> plan(List<Class<?>> from, List<Class<?>> to) {
        List<Step> out = new ArrayList<>();
        return match(from, 0, to, 0, out) ? out : null;
    }

    private static boolean match(List<Class<?>> from, int i, List<Class<?>> to, int j, List<Step> out) {
        int restFrom = from.size() - i, restTo = to.size() - j;
        if (restFrom == 0 && restTo == 0) return true;
        Class<?> a = restFrom > 0 ? from.get(i) : null, b = restTo > 0 ? to.get(j) : null;
        if (a != null && b != null) {
            if (one(a, b) && step(Step.ONE, from, i, to, j, out)) return true;
            if (b == int.class && restTo >= 3 && kind(a, "blockpos") && ints(to, j) && step(Step.SPLIT_POS, from, i, to, j, out)) return true;
            if (a == int.class && restFrom >= 3 && kind(b, "blockpos") && ints(from, i) && step(Step.JOIN_POS, from, i, to, j, out)) return true;
            if (kind(a, "blockstate") && restTo >= 2 && kind(b, "block") && to.get(j + 1) == int.class && step(Step.SPLIT_STATE, from, i, to, j, out)) return true;
            if (kind(a, "block") && restFrom >= 2 && kind(b, "blockstate") && from.get(i + 1) == int.class && step(Step.JOIN_STATE, from, i, to, j, out)) return true;
            if (b == int.class && kind(a, "facing") && step(Step.SIDE_TO_INT, from, i, to, j, out)) return true;
            if (a == int.class && kind(b, "facing") && step(Step.INT_TO_SIDE, from, i, to, j, out)) return true;
        }
        if (b == null && optional(a) && step(Step.DROP, from, i, to, j, out)) return true;
        return a == null && optional(b) && step(Step.FILL, from, i, to, j, out);
    }

    private static boolean step(Step s, List<Class<?>> from, int i, List<Class<?>> to, int j, List<Step> out) {
        out.add(s);
        if (match(from, i + s.takes, to, j + s.gives, out)) return true;
        out.remove(out.size() - 1);
        return false;
    }

    private static boolean ints(List<Class<?>> l, int at) {
        return l.get(at) == int.class && l.get(at + 1) == int.class && l.get(at + 2) == int.class;
    }

    private static boolean one(Class<?> a, Class<?> b) {
        return a == b || CrossVersion.convertible(a, b) || a.isPrimitive() && b.isPrimitive() && MethodHandles.identity(a).type().parameterType(0) == b;
    }

    private static boolean optional(Class<?> c) {
        return c != null && (kind(c, "itemstack") || kind(c, "hand"));
    }

    /** {@code target} (its first {@code skip} parameters are the receiver) taking the caller's arguments of {@code type}. */
    static MethodHandle fold(MethodHandle target, List<Step> steps, MethodType type, int skip) {
        Class<?>[] params = target.type().parameterArray();
        MethodHandle spread = target.asFixedArity().asType(target.type().generic()).asSpreader(Object[].class, params.length);
        MethodHandle h = MethodHandles.insertArguments(RUN, 0, spread, steps.toArray(new Step[0]), params, skip);
        return h.asCollector(Object[].class, type.parameterCount()).asType(type.changeReturnType(Object.class));
    }

    @SuppressWarnings("unused") // RUN
    private static Object run(MethodHandle target, Step[] steps, Class<?>[] params, int skip, Object[] in) throws Throwable {
        Object[] out = new Object[params.length];
        System.arraycopy(in, 0, out, 0, skip);
        int i = skip, j = skip;
        for (Step s : steps) {
            switch (s) {
                case ONE -> out[j] = params[j].isPrimitive() ? in[i] : CrossVersion.convert(in[i], params[j]);
                case SPLIT_POS -> {
                    BlockPos p = in[i] == null ? BlockPos.ZERO : (BlockPos) CrossVersion.modern(in[i]);
                    out[j] = p.getX();
                    out[j + 1] = p.getY();
                    out[j + 2] = p.getZ();
                }
                case JOIN_POS -> out[j] = CrossVersion.convert(new BlockPos((Integer) in[i], (Integer) in[i + 1], (Integer) in[i + 2]), params[j]);
                case SPLIT_STATE -> {
                    out[j] = CrossVersion.convert(in[i], params[j]);
                    out[j + 1] = CrossVersion.metaOf(in[i], params[j]);
                }
                case JOIN_STATE -> out[j] = CrossVersion.stateOf(in[i], (Integer) in[i + 1], params[j]);
                case SIDE_TO_INT -> out[j] = in[i] == null ? -1 : ((Direction) CrossVersion.modern(in[i])).get3DDataValue();
                case INT_TO_SIDE -> {
                    int side = (Integer) in[i];
                    out[j] = side < 0 || side > 5 ? null : CrossVersion.convert(Direction.from3DDataValue(side), params[j]);
                }
                case DROP -> { }
                case FILL -> out[j] = CrossVersion.empty(params[j]);
            }
            i += s.takes;
            j += s.gives;
        }
        return target.invokeExact(out);
    }
}

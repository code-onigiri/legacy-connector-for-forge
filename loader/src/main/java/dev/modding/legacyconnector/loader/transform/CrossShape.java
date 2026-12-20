package dev.modding.legacyconnector.loader.transform;

import java.util.List;
import java.util.Map;
import org.objectweb.asm.Type;

/**
 * Whether a method of one legacy version's API can take a call written for another version's: the same parameters, or the same things in the shape
 * the other version gives them (a {@code BlockPos} for {@code x, y, z}, an {@code IBlockState} for a block and its metadata, an
 * {@code EnumFacing} for a side number). Works on the descriptors as the jars hold them ({@code net/minecraft/...}); the run time links the call
 * by the same rules ({@code core.crossversion.CrossFold}): keep the two in step.
 */
public final class CrossShape {
    private static final String MC = "net/minecraft/";
    private static final String POS = "L" + MC + "util/math/BlockPos;", STATE = "L" + MC + "block/state/IBlockState;", BLOCK = "L" + MC + "block/Block;",
            FACING = "L" + MC + "util/EnumFacing;", FORGE_SIDE = "Lnet/minecraftforge/common/util/ForgeDirection;", STACK = "L" + MC + "item/ItemStack;",
            HAND = "L" + MC + "util/EnumHand;", OBJECT = "Ljava/lang/Object;";

    /** Game types that moved or were renamed between 1.7.10 and 1.12.2 and have a conversion. */
    private static final Map<String, String> MOVED = Map.of(
            POS, "L" + MC + "util/ChunkCoordinates;",
            "L" + MC + "util/math/Vec3d;", "L" + MC + "util/Vec3;",
            "L" + MC + "util/math/AxisAlignedBB;", "L" + MC + "util/AxisAlignedBB;",
            "L" + MC + "util/math/RayTraceResult;", "L" + MC + "util/MovingObjectPosition;",
            "L" + MC + "client/renderer/texture/TextureAtlasSprite;", "L" + MC + "util/IIcon;",
            FACING, FORGE_SIDE,
            STATE, BLOCK);

    private CrossShape() {}

    /** Whether a method with {@code target}'s parameters takes arguments of {@code caller}'s (return types are not compared). */
    public static boolean fits(String caller, String target) {
        return match(names(caller), 0, names(target), 0);
    }

    private static List<String> names(String desc) {
        return java.util.Arrays.stream(Type.getArgumentTypes(desc)).map(Type::getDescriptor).toList();
    }

    private static boolean match(List<String> from, int i, List<String> to, int j) {
        int restFrom = from.size() - i, restTo = to.size() - j;
        if (restFrom == 0 && restTo == 0) return true;
        String a = restFrom > 0 ? from.get(i) : null, b = restTo > 0 ? to.get(j) : null;
        if (a == null) return optional(b) && match(from, i, to, j + 1);
        if (b == null) return optional(a) && match(from, i + 1, to, j);
        if (same(a, b) && match(from, i + 1, to, j + 1)) return true;
        if (a.equals(POS) && ints(to, j) && match(from, i + 1, to, j + 3)) return true;
        if (b.equals(POS) && ints(from, i) && match(from, i + 3, to, j + 1)) return true;
        if (a.equals(STATE) && b.equals(BLOCK) && restTo >= 2 && to.get(j + 1).equals("I") && match(from, i + 1, to, j + 2)) return true;
        if (a.equals(BLOCK) && b.equals(STATE) && restFrom >= 2 && from.get(i + 1).equals("I") && match(from, i + 2, to, j + 1)) return true;
        return (a.equals(FACING) && b.equals("I") || a.equals("I") && b.equals(FACING)) && match(from, i + 1, to, j + 1);
    }

    private static boolean ints(List<String> l, int at) {
        return l.size() - at >= 3 && l.get(at).equals("I") && l.get(at + 1).equals("I") && l.get(at + 2).equals("I");
    }

    private static boolean optional(String t) {
        return t.equals(STACK) || t.equals(HAND);
    }

    static boolean same(String a, String b) {
        if (a.equals(b)) return true;
        if (a.startsWith("[") && b.startsWith("[")) return same(a.substring(1), b.substring(1));
        if (a.equals(OBJECT)) return b.length() > 1;
        if (b.equals(OBJECT)) return a.length() > 1;
        // the state of a block stands for the block where only the block is asked for, not the other way round (its metadata would be lost)
        return b.equals(MOVED.get(a)) || a.equals(MOVED.get(b)) && !b.equals(STATE);
    }
}

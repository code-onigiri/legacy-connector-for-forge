package dev.modding.legacyconnector.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Applies the order a mod gave FML's active mod list to the list the lifecycle runs. */
final class ModListOrder {
    private ModListOrder() {}

    /** {@code mods} with the ones named in {@code wanted} in that order, in the places they held together; all others stay where they are. */
    static <T> List<T> apply(List<T> mods, List<T> wanted) {
        Set<T> known = new HashSet<>(mods);
        Set<T> moved = new java.util.LinkedHashSet<>();
        for (T mod : wanted) if (known.contains(mod)) moved.add(mod);
        var next = moved.iterator();
        List<T> out = new ArrayList<>(mods.size());
        for (T mod : mods) out.add(moved.contains(mod) ? next.next() : mod);
        return out;
    }
}

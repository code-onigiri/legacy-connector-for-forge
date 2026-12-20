package dev.modding.legacyconnector.compat.thaumcraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Compat label: Thaumcraft 4 aspect tags against the aspects of the native Thaumaturge. Thaumaturge follows Thaumcraft 6's aspect set;
 * Thaumcraft 4.2 had fifteen compound aspects that set dropped. The table below holds them with their Thaumcraft 4 components; an
 * amount of a dropped aspect is split over the components that exist natively (each gets half the amount, rounded up, at least 1),
 * recursively. Every other tag keeps its name ({@code thaumaturge:<tag>}); a tag nobody knows (an addon's own aspect) maps to nothing.
 */
public final class Tc4Aspects {
    private Tc4Aspects() {}

    /** Aspects of the native mod (Thaumaturge 1.1, {@code TTAspects}). */
    public static final Set<String> NATIVE = Set.of("aer", "terra", "ignis", "aqua", "ordo", "perditio", "vacuos", "lux", "motus", "gelum",
            "vitreus", "metallum", "victus", "mortuus", "potentia", "permutatio", "praecantatio", "auram", "alkimia", "vitium", "tenebrae",
            "alienis", "volatus", "herba", "instrumentum", "fabrico", "machina", "vinculum", "spiritus", "cognitio", "sensus", "aversio",
            "praemunio", "desiderium", "exanimis", "bestia", "humanus");

    /** Thaumcraft 4.2 aspects Thaumaturge lacks, with their Thaumcraft 4 components. */
    static final Map<String, String[]> DROPPED = new LinkedHashMap<>();
    static {
        DROPPED.put("tempestas", new String[] {"aer", "aqua"});
        DROPPED.put("pannus", new String[] {"instrumentum", "bestia"});
        DROPPED.put("telum", new String[] {"instrumentum", "ignis"});
        DROPPED.put("tutamen", new String[] {"instrumentum", "terra"});
        DROPPED.put("meto", new String[] {"herba", "instrumentum"});
        DROPPED.put("fames", new String[] {"victus", "vacuos"});
        DROPPED.put("lucrum", new String[] {"humanus", "fames"});
        DROPPED.put("iter", new String[] {"motus", "terra"});
        DROPPED.put("limus", new String[] {"victus", "aqua"});
        DROPPED.put("sano", new String[] {"victus", "ordo"});
        DROPPED.put("venenum", new String[] {"aqua", "mortuus"});
        DROPPED.put("corpus", new String[] {"mortuus", "bestia"});
        DROPPED.put("arbor", new String[] {"aer", "herba"});
        DROPPED.put("messis", new String[] {"herba", "humanus"});
        DROPPED.put("perfodio", new String[] {"humanus", "terra"});
    }

    /** The native aspect ids ({@code thaumaturge:tag}) and amounts a Thaumcraft 4 aspect amount stands for, merged into {@code out}. */
    public static void add(Map<String, Integer> out, String tc4Tag, int amount) {
        if (tc4Tag == null || amount <= 0) return;
        String tag = tc4Tag.toLowerCase(Locale.ROOT);
        if (NATIVE.contains(tag)) {
            out.merge("thaumaturge:" + tag, amount, Integer::sum);
            return;
        }
        String[] parts = DROPPED.get(tag);
        if (parts == null) return;
        int each = Math.max(1, (amount + 1) / 2);
        for (String part : parts) add(out, part, each);
    }

    /** True when the tag maps to something native (itself or its components). */
    public static boolean known(String tc4Tag) {
        if (tc4Tag == null) return false;
        String tag = tc4Tag.toLowerCase(Locale.ROOT);
        return NATIVE.contains(tag) || DROPPED.containsKey(tag);
    }

    /** All Thaumcraft 4 tags the table does not cover from a list (custom addon aspects), for the report. */
    public static List<String> unknown(Iterable<String> tags) {
        List<String> out = new ArrayList<>();
        for (String t : tags) if (!known(t)) out.add(t);
        return out;
    }
}

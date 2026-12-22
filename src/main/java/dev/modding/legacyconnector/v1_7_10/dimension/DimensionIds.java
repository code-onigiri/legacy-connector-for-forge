package dev.modding.legacyconnector.v1_7_10.dimension;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dimension and provider type ids that two mods both picked. 1.7.10 had one global int space: a pack whose mods' configs named the same id
 * crashed with Forge's "One is already registered". Here a dimension is its provider class's mod plus the id that mod registered, so two
 * mods may both own id 7:
 *
 * <ul>
 *   <li>The first mod keeps id 7 as its internal id, so a pack without conflicts behaves exactly as before (keys, saves, names).</li>
 *   <li>A later mod registering 7 gets a hidden internal id ({@link #HIDDEN_BASE} and up), derived from its mod id and 7, so it is the same
 *       on every start and on both sides. The layer's tables, levels and generators use internal ids; mods never see a hidden one: providers
 *       carry the mod's own id in {@code dimensionId}, entities report it in {@code dimension}.</li>
 *   <li>An id that mods hand back to the API ({@code getWorld(7)}, {@code travelToDimension(7)}) is mapped back here. Only an id two mods own
 *       needs the caller: the first class on the stack that belongs to one of the owners decides; nobody's code on the stack (the layer,
 *       commands) means the first owner. Ids without a conflict are a map lookup.</li>
 * </ul>
 *
 * The level key of a hidden dimension is its configured name, else {@code <mod>:dim/<id>}; {@code legacyconnector:dim/<id>} stays the
 * first owner's.
 */
public final class DimensionIds {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    /** First hidden internal id: far above any id a 1.7.10 config used. */
    public static final int HIDDEN_BASE = 0x40000000;

    private DimensionIds() {}

    /** One owner's claim on a legacy id. */
    public record Claim(String owner, int legacy, int internal) {}

    /** A table of claims: dimensions or provider types. */
    public static final class Table {
        private final String what;
        private final Map<Integer, List<Claim>> byLegacy = new ConcurrentHashMap<>();
        private final Map<Integer, Claim> byInternal = new ConcurrentHashMap<>();

        Table(String what) {
            this.what = what;
        }

        /** Records the first owner of a legacy id (internal = legacy). */
        public void first(int id, String owner) {
            Claim c = new Claim(norm(owner), id, id);
            byLegacy.computeIfAbsent(id, k -> new CopyOnWriteArrayList<>()).add(0, c);
            byInternal.put(id, c);
        }

        /** True if {@code owner} already holds legacy id {@code id} (the same mod registering it twice: Forge's error stays). */
        public boolean holds(int id, String owner) {
            List<Claim> list = byLegacy.get(id);
            if (list == null) return false;
            String o = norm(owner);
            for (Claim c : list) if (c.owner != null && c.owner.equals(o)) return true;
            return false;
        }

        /** A hidden internal id for {@code owner}'s claim on {@code id}, which another mod holds. */
        public synchronized int hide(int id, String owner, java.util.function.IntPredicate used) {
            String o = norm(owner);
            int h = HIDDEN_BASE + Math.floorMod((o + ":" + id).hashCode(), 0x10000000);
            while (byInternal.containsKey(h) || used.test(h)) h = h + 1 < 0 ? HIDDEN_BASE : h + 1;
            Claim c = new Claim(o, id, h);
            byLegacy.computeIfAbsent(id, k -> new CopyOnWriteArrayList<>()).add(c);
            byInternal.put(h, c);
            List<Claim> all = byLegacy.get(id);
            LOG.info("Two mods use {} id {} ({}): {} gets it as hidden id {}; the mods still see {}", what, id,
                    all.stream().map(Claim::owner).toList(), o, h, id);
            return h;
        }

        public void remove(int internal) {
            Claim c = byInternal.remove(internal);
            if (c == null) return;
            List<Claim> list = byLegacy.get(c.legacy);
            if (list != null) {
                list.remove(c);
                if (list.isEmpty()) byLegacy.remove(c.legacy);
            }
        }

        /** The id mods see for internal id {@code internal}. */
        public int legacyOf(int internal) {
            if (internal < HIDDEN_BASE) return internal;
            Claim c = byInternal.get(internal);
            return c == null ? internal : c.legacy;
        }

        /** The owner of a hidden internal id, else null. */
        public String hiddenOwner(int internal) {
            if (internal < HIDDEN_BASE) return null;
            Claim c = byInternal.get(internal);
            return c == null ? null : c.owner;
        }

        /** True when more than one mod owns legacy id {@code id}. */
        public boolean shared(int id) {
            List<Claim> list = byLegacy.get(id);
            return list != null && list.size() > 1;
        }

        /** The internal id of legacy id {@code id} as {@code owner} means it (null owner: the caller on the stack). */
        public int resolve(int id, String owner) {
            if (id >= HIDDEN_BASE) return id;
            List<Claim> list = byLegacy.get(id);
            if (list == null || list.size() < 2) return id;
            String o = owner != null ? norm(owner) : caller(list);
            if (o != null) for (Claim c : list) if (o.equals(c.owner)) return c.internal;
            return list.get(0).internal;
        }

        /** The internal id of legacy id {@code id} for an object of {@code cls} (a provider asking for its own dimension). */
        public int resolveFor(Class<?> cls, int id) {
            if (id >= HIDDEN_BASE || !shared(id)) return id;
            return resolve(id, ownerOf(cls));
        }
    }

    public static final Table DIMENSIONS = new Table("dimension");
    public static final Table TYPES = new Table("provider type");

    /** The legacy mod id of a class from a legacy mod's jar, else null (the layer, Minecraft, NeoForge, the JDK). */
    public static String ownerOf(Class<?> cls) {
        return cls == null ? null : OWNER.get(cls);
    }

    /** The mod whose jar holds {@code type}, one of them by {@link #ownerInJar} when the jar holds several; null if none does. */
    public static dev.modding.legacyconnector.core.LegacyModRecord ownerRecord(Class<?> type) {
        var records = new java.util.HashMap<String, dev.modding.legacyconnector.core.LegacyModRecord>();
        var sameJar = new java.util.TreeMap<String, String>(); // main class -> legacy id
        for (var record : jarMods(type)) {
            sameJar.put(record.mainClass.getName(), record.legacyId);
            records.put(record.legacyId, record);
        }
        return records.get(ownerInJar(type.getName(), sameJar));
    }

    /** The mods whose jar holds {@code type}. */
    static List<dev.modding.legacyconnector.core.LegacyModRecord> jarMods(Class<?> type) {
        List<dev.modding.legacyconnector.core.LegacyModRecord> out = new java.util.ArrayList<>();
        for (var record : dev.modding.legacyconnector.core.LegacyMods.all()) {
            Class<?> main = record.mainClass;
            if (main == null || record.legacyId == null) continue;
            if (type.getModule().isNamed() ? main.getModule() == type.getModule() : main.getClassLoader() == type.getClassLoader()) out.add(record);
        }
        return out;
    }

    /**
     * The mod of a jar that owns {@code provider}: the one whose main class's package holds it (the innermost), else the first by class name.
     * GregTech's jar holds over a dozen mods, and their load order differs between launches: the owner names the dimension, and a saved world
     * does not open when that name is gone.
     *
     * @param mods main class name to legacy id, sorted
     */
    public static String ownerInJar(String provider, java.util.SortedMap<String, String> mods) {
        String best = null;
        int bestLength = 0;
        for (var mod : mods.entrySet()) {
            int length = mod.getKey().lastIndexOf('.') + 1;
            if (length > bestLength && provider.startsWith(mod.getKey().substring(0, length))) {
                best = mod.getValue();
                bestLength = length;
            }
        }
        return best != null || mods.isEmpty() ? best : mods.get(mods.firstKey());
    }

    /**
     * The mod of a jar that owns {@code provider}: the one whose main class shares the longest package with it, among equals the first by id.
     * GregTech's jar holds over a dozen mods, and their load order differs between launches: the owner names the dimension, and a saved world
     * does not open when that name is gone.
     *
     * @param mods main class name to legacy id
     */
    public static String ownerInJar(String provider, Map<String, String> mods) {
        String best = null;
        int longest = -1;
        for (var mod : mods.entrySet()) {
            String main = mod.getKey();
            int common = 0;
            for (int i = 0; i < main.length() && i < provider.length() && main.charAt(i) == provider.charAt(i); i++) {
                if (provider.charAt(i) == '.') common = i + 1;
            }
            if (common > longest || common == longest && mod.getValue().compareToIgnoreCase(best) < 0) {
                longest = common;
                best = mod.getValue();
            }
        }
        return best;
    }

    private static final ClassValue<String> OWNER = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            String n = type.getName();
            if (n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("sun.") || n.startsWith("legacyconnector.")
                    || n.startsWith("dev.modding.legacyconnector.") || n.startsWith("net.minecraft.") || n.startsWith("net.minecraftforge.") || n.startsWith("net.neoforged.")
                    || n.startsWith("com.mojang.") || n.startsWith("org.openjdk.nashorn.")) return null;
            try {
                var record = ownerRecord(type);
                if (record != null) return norm(record.legacyId);
            } catch (RuntimeException | LinkageError e) {
                // unknown
            }
            return null;
        }
    };

    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** The owner among {@code claims} whose code is nearest on the stack, else null. */
    private static String caller(List<Claim> claims) {
        return WALKER.walk(frames -> frames.map(f -> ownerOf(f.getDeclaringClass())).filter(o -> {
            if (o == null) return false;
            for (Claim c : claims) if (o.equals(c.owner)) return true;
            return false;
        }).findFirst().orElse(null));
    }

    /** The legacy mod whose code is nearest on the stack, else null. */
    public static String callerMod() {
        return WALKER.walk(frames -> frames.map(f -> ownerOf(f.getDeclaringClass())).filter(java.util.Objects::nonNull).findFirst().orElse(null));
    }

    static String norm(String owner) {
        return owner == null ? null : owner.toLowerCase(Locale.ROOT);
    }
}

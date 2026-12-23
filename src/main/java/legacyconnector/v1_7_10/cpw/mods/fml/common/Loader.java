package legacyconnector.v1_7_10.cpw.mods.fml.common;

import dev.modding.legacyconnector.core.flags.Flags;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import dev.modding.legacyconnector.core.LegacyModRecord;
import dev.modding.legacyconnector.core.LegacyMods;
import dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710;

public class Loader {
    public static final String MC_VERSION = "1.7.10";
    private static final Loader INSTANCE = new Loader();
    /** Read reflectively by mods that show it (Custom Main Menu's #mcpversion#). */
    /** FML's game directory field; mods (CodeChickenCore's CommonUtils.getMinecraftDir) read it by reflection. */
    private static final File minecraftDir = FMLPaths.GAMEDIR.get().toFile();
    private static String mcpversion = "9.05";

    public String getFMLVersionString() {
        return "7.10.99.99";
    }

    /**
     * FML 1.5.2 {@code getCrashInformation()}: the "FML" section of a crash report, one line per mod with its id, name and version (the original listed the mod
     * states too). Empty before the mods are known, as FML answered before its setup.
     */
    public String getCrashInformation() {
        StringBuilder out = new StringBuilder();
        for (ModContainer mod : getIndexedModList().values()) {
            if (out.length() > 0) out.append('\n');
            out.append('\t').append(mod.getModId()).append(' ').append(mod.getName()).append(' ').append(mod.getVersion());
        }
        return out.toString();
    }

    /** FML's private game directory field; CodeChickenCore reads it reflectively (CommonUtils.getMinecraftDir). */

    public static Loader instance() {
        return INSTANCE;
    }

    /**
     * True for legacy mods (by legacy id), for platform ids legacy code probes for, and for modern NeoForge mods
     * whose id equals the normalized legacy id (so {@code isModLoaded("Baubles")} finds a modern "baubles").
     */
    /** Mod containers of legacy coremods (FML registered them as mods; mods check their ids). */
    private static final List<ModContainer> MCC$CORE_CONTAINERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile LoaderState mcc$state = LoaderState.LOADING;

    /** Lifecycle buses of coremod containers that registered handlers (Binnie Patcher registers ore dictionary entries this way). */
    private static final List<com.google.common.eventbus.EventBus> MCC$CORE_BUSES = new java.util.concurrent.CopyOnWriteArrayList<>();
    static {
        MCC$CORE_BUSES.add(LoadController.mcc$master());
    }
    /** FML's load controller (mods reach the lifecycle bus through it by reflection). */
    private final LoadController modController = new LoadController();

    public static void mcc$registerCoreModBus(ModContainer container) {
        try {
            com.google.common.eventbus.EventBus bus = new com.google.common.eventbus.EventBus(container.getModId());
            if (container.registerBus(bus, INSTANCE.modController)) MCC$CORE_BUSES.add(bus);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/CoreMods").warn("Coremod container {} could not register its event bus: {}", container.getModId(), e.toString());
        }
    }

    public static void mcc$postToCoreModBuses(Object event) {
        for (com.google.common.eventbus.EventBus bus : MCC$CORE_BUSES) {
            try {
                bus.post(event);
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/CoreMods").warn("A coremod container failed handling {}: {}", event.getClass().getSimpleName(), e.toString());
            }
        }
    }

    public static void mcc$addCoreModContainer(ModContainer container) {
        if (container != null && container.getModId() != null) MCC$CORE_CONTAINERS.add(container);
    }

    public static boolean mcc$isLoading() {
        return mcc$state.ordinal() >= LoaderState.CONSTRUCTING.ordinal() && mcc$state.ordinal() <= LoaderState.POSTINITIALIZATION.ordinal();
    }

    public static void mcc$setState(LoaderState state) {
        mcc$state = state;
    }

    /**
     * Mods find an API through its package ({@code Package.getPackage(name).getAnnotation(API.class)}), which only exists
     * once a class of the package has loaded; the API's owner had usually loaded it by then in 1.7.10. Loading every
     * API package-info first makes the check independent of the order mods load in.
     */
    private static volatile boolean mcc$apiPackagesLoaded;

    public static void mcc$loadApiPackages(ClassLoader loader) {
        if (mcc$apiPackagesLoaded) return;
        mcc$apiPackagesLoaded = true;
        for (String pkg : Flags.LEGACY_API_PACKAGES.get("").split(",")) {
            if (pkg.isEmpty()) continue;
            try {
                Class.forName(pkg + ".package-info", false, loader);
            } catch (ClassNotFoundException | LinkageError ignored) {
                // a stripped or absent package-info: the API is checked by mod id only
            }
        }
    }

    public static boolean isModLoaded(String modname) {
        if (modname == null) return false;
        for (ModContainer c : MCC$CORE_CONTAINERS) if (modname.equals(c.getModId())) return true;
        String lower = modname.toLowerCase(Locale.ROOT);
        if (lower.equals("forge") || lower.equals("fml") || lower.equals("mcp") || lower.equals("minecraft")) return true;
        // a mod of the same name for another legacy version is not this one (its integration would crash on it), unless its API is the same there:
        // then every call links through the cross-version bridge
        if (LegacyMods.onlyOtherVersions(modname, "1.7.10")) return LegacyMods.crossVersionLinkable(modname, "1.7.10");
        var record = LegacyMods.byLegacyId(modname);
        if (record != null) {
            // a mod that crashed while constructing or in preInit is disabled and its content hidden: other mods' integration must skip it, as
            // it would for an absent mod (its blocks and items are null); one that stopped later is partly loaded and still counts
            return !dev.modding.legacyconnector.core.LegacyLifecycle.hasFailed(record)
                    || dev.modding.legacyconnector.core.LegacyLifecycle.isPartlyLoaded(record);
        }
        if (LegacyMods.presentOnDisk(modname, "1.7.10")) return true;
        // Legacy libraries replaced by a modern mod (LibraryBridges in the loader) count as loaded.
        for (String bridged : Flags.BRIDGED_MODS.get("").split(",")) {
            if (!bridged.isEmpty() && bridged.equalsIgnoreCase(modname)) return true;
        }
        // A modern mod of the same id is not the legacy one: legacy integrations call the legacy API (ChromatiCraft registered its
        // Forestry bee frame for ATM10's modern Forestry and failed on the missing forestry.api classes). Bridged APIs are above.
        return false;
    }

    /** Minecraft's entry in the mod list. */
    public MinecraftDummyContainer getMinecraftModContainer() {
        return (MinecraftDummyContainer) pseudo("Minecraft");
    }

    private static volatile ModClassLoader mcc$modClassLoader;

    /** The class loader of the legacy mods (mods load each other's classes by name through it). */
    public ClassLoader getModClassLoader() {
        if (mcc$modClassLoader == null) {
            synchronized (Loader.class) {
                if (mcc$modClassLoader == null) mcc$modClassLoader = new ModClassLoader(Loader.class.getClassLoader());
            }
        }
        return mcc$modClassLoader;
    }

    public File getConfigDir() {
        return FMLPaths.CONFIGDIR.get().toFile();
    }

    public List<ModContainer> getModList() {
        return new ArrayList<>(getIndexedModList().values());
    }

    public List<ModContainer> getActiveModList() {
        return modController.getActiveModList();
    }

    /** Reorder only the 1.7 slots in a phase snapshot. Deferred mods and other versions keep their own lifecycle. */
    public static void mcc$orderPhase(List<LegacyModRecord> phase) {
        if (phase.stream().noneMatch(m -> m.platformData instanceof LegacyModContainer1710)) return;
        var remaining = new java.util.LinkedHashSet<LegacyModRecord>();
        for (var m : phase) if (m.platformData instanceof LegacyModContainer1710) remaining.add(m);
        var ordered = new ArrayList<LegacyModRecord>(remaining.size());
        for (var c : INSTANCE.getActiveModList()) {
            if (c instanceof LegacyModContainer1710 mod && remaining.remove(mod.record())) ordered.add(mod.record());
        }
        ordered.addAll(remaining);
        for (int i = 0, next = 0; i < phase.size(); i++) {
            if (phase.get(i).platformData instanceof LegacyModContainer1710) phase.set(i, ordered.get(next++));
        }
    }

    private static final Map<String, ModContainer> PSEUDO = new java.util.concurrent.ConcurrentHashMap<>();

    private static ModContainer mcc$container(String id, String name, String version) {
        ModMetadata md = new ModMetadata();
        md.modId = id;
        md.name = name;
        md.version = version;
        DummyModContainer c = new DummyModContainer(md);
        c.mcc$source = new java.io.File(id.equals("Minecraft") ? "minecraft.jar" : "minecraftforge-universal.jar");
        return c;
    }

    private static ModContainer pseudo(String id) {
        return PSEUDO.computeIfAbsent(id, k -> {
            if (k.equals("Minecraft")) return new MinecraftDummyContainer(MC_VERSION);
            return mcc$container(k, k, switch (k) {
                case "Forge" -> "10.13.4.1614";
                case "FML" -> "7.10.99.99";
                case "mcp" -> "9.05";
                case "Minecraft" -> "1.7.10";
                default -> {
                    var record = LegacyMods.byLegacyId(k);
                    yield record == null || record.modVersion() == null || record.modVersion().isBlank() ? "1.0.0" : record.modVersion();
                }
            });
        });
    }

    /** Mod container -> the mod's instance (FML's registry of {@code @Mod} objects). */
    /** 1.4.7: the same pairs the other way round, mod instance to container. */
    public com.google.common.collect.BiMap<Object, ModContainer> getReversedModObjectList() {
        return getModObjectList().inverse();
    }

    public com.google.common.collect.BiMap<ModContainer, Object> getModObjectList() {
        com.google.common.collect.BiMap<ModContainer, Object> map = com.google.common.collect.HashBiMap.create();
        for (ModContainer c : getModList()) {
            Object mod = c.getMod();
            if (mod != null && !map.containsValue(mod)) map.put(c, mod);
        }
        return map;
    }

    /** The indexed mod list: every id {@link #isModLoaded} says yes to has a container (any case; mods of another legacy version whose API links too). */
    private static final class IdMap extends LinkedHashMap<String, ModContainer> {
        @Override
        public ModContainer get(Object key) {
            ModContainer c = super.get(key);
            if (c != null || !(key instanceof String s)) return c;
            for (var e : entrySet()) if (e.getKey().equalsIgnoreCase(s)) return e.getValue();
            return isModLoaded(s) ? pseudo(s) : null;
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }
    }

    public Map<String, ModContainer> getIndexedModList() {
        Map<String, ModContainer> out = new IdMap();
        for (LegacyModRecord r : LegacyMods.ordered()) {
            if (r.platformData instanceof LegacyModContainer1710 c) out.put(r.legacyId, c);
        }
        for (ModContainer c : MCC$CORE_CONTAINERS) out.putIfAbsent(c.getModId(), c);
        // Forge itself and the libraries bridged to modern mods are "mods" too (mods read their versions).
        for (String id : new String[] {"Forge", "FML", "mcp", "Minecraft"}) out.computeIfAbsent(id, Loader::pseudo);
        for (String bridged : Flags.BRIDGED_MODS.get("").split(",")) {
            if (!bridged.isEmpty()) out.computeIfAbsent(bridged, Loader::pseudo);
        }
        // While the coremods run (before any mod container exists) isModLoaded already answers true for the legacy mods found on disk:
        // the index must hold an entry for each, or code that tests isModLoaded and then reads the container dereferences null.
        for (String present : LegacyMods.presentIdsOnDisk("1.7.10")) out.computeIfAbsent(present, Loader::pseudo);
        ModMetadata.mcc$linkFamilies(out);
        return out;
    }

    /** The mod whose code runs: the one being loaded or, as FML's {@code findActiveContainerFromStack}, that of the nearest mod class on the stack. */
    public ModContainer activeModContainer() {
        ModContainer active = LegacyModContainer1710.active();
        if (active != null) return active;
        String id = dev.modding.legacyconnector.core.degraded.Ledgers.ownerFromStack();
        for (LegacyModRecord r : LegacyMods.ordered()) {
            if (r.legacyId.equals(id) && r.platformData instanceof LegacyModContainer1710 c) return c;
        }
        return null;
    }

    public String getMCVersionString() {
        return "Minecraft " + MC_VERSION;
    }

    public String getMCPVersionString() {
        return "MCP 9.05";
    }

    public boolean hasReachedState(LoaderState state) {
        return mcc$state.ordinal() >= state.ordinal() && mcc$state != LoaderState.ERRORED;
    }

    public boolean isInState(LoaderState state) {
        return mcc$state == state;
    }

    public LoaderState getLoaderState() {
        return mcc$state;
    }

}

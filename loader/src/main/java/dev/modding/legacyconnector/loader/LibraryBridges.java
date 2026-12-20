package dev.modding.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Legacy libraries that were never updated, replaced by their modern equivalent instead of being loaded: when the
 * modern mod is installed, the legacy library jar is skipped and every reference to its API package is relocated
 * into the shim, where the API is re-implemented on top of the modern mod (like Connector Extras bridges Trinkets
 * to Curios). Without the modern mod, the legacy library is translated and loaded as usual.
 */
public final class LibraryBridges {
    /**
     * @param legacyModId  the legacy library mod this bridge replaces, or null when the API is only shaded into other mods
     * @param apiRoot      internal-name package root of the legacy API, re-implemented under the shim prefix
     * @param modernModId  modern mod the bridge needs, or null when it targets NeoForge itself (always active)
     * @param configKey    {@code bridges.<configKey>.enabled} in config/legacyconnector.properties switches the bridge off
     */
    public record Bridge(String legacyModId, String apiRoot, String modernModId, String configKey) {}

    public static final List<Bridge> KNOWN = java.util.stream.Stream.concat(java.util.stream.Stream.of(
            new Bridge("Baubles", "baubles/api/", "curios", "baubles"),
            // Mods also call Baubles' PlayerHandler / InventoryBaubles directly (Botania's Flight Tiara and Travel Belt).
            new Bridge("Baubles", "baubles/common/", "curios", "baubles"),
            // Waila tooltip providers are shown through Jade.
            new Bridge("Waila", "mcp/mobius/waila/", "jade", "waila"),
            // 1.12.2 The One Probe providers (mods register them through TOP's IMC callback, a direct call or blocks implementing
            // IProbeInfoAccessor) run on the server and are drawn as Jade tooltip lines. A TOP 1.12.2 jar itself is not loaded; a modern
            // (1.21.1) TOP is left alone, the legacy providers only reach Jade.
            new Bridge("theoneprobe", "mcjty/theoneprobe/", "jade", "theoneprobe1122"),
            // NEI recipe handlers and hidden items are shown through JEI.
            new Bridge("NotEnoughItems", "codechicken/nei/", "jei", "nei"),
            // JEI 4 (1.12.2) plugins run on the modern JEI: their categories, recipes, catalysts and click areas become modern ones (the 1.12.2 shim's
            // mezz.jei.api, runtime compat/jei/Jei1122Bridge). JEI's API packages share names with the modern JEI's, so the legacy ones are relocated.
            // A JEI 1.12.2 jar itself (mod id "jei") is not loaded.
            new Bridge("jei", "mezz/jei/", "jei", "jei1122"),
            // Native CraftTweaker hosts legacy add-on command callbacks under its Brigadier command tree.
            new Bridge("crafttweaker", "crafttweaker/mc1120/commands/CraftTweakerCommand", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/mc1120/commands/CTChatCommand", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/IAction", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/CraftTweakerAPI", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/api/item/IIngredient", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/api/item/IngredientStack", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/api/oredict/IOreDictEntry", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/api/item/IItemStack", "crafttweaker", "crafttweaker1122"),
            new Bridge("crafttweaker", "crafttweaker/api/minecraft/CraftTweakerMC", "crafttweaker", "crafttweaker1122"),
            // Patchouli's API (1.12.2: books, multiblocks, custom components) runs on the modern Patchouli; books legacy mods ship as
            // resources are converted into its data/<mod>/patchouli_books format by the runtime.
            new Bridge("patchouli", "vazkii/patchouli/api/", "patchouli", "patchouli"),
            // NEI always came with CodeChickenLib, so NEI integrations use it too (DragonAPI's tooltip handlers: GuiDraw, Rectangle4i).
            // Without a legacy CodeChickenLib jar its API is synthesized with the bridged NEI; a real CodeChickenLib is loaded instead.
            new Bridge(null, "codechicken/lib/", "jei", "nei"),
            // CoFH's RF energy API (shaded by most 1.7.10 tech mods) is backed by NeoForge's Energy capability.
            new Bridge(null, "cofh/api/energy/", null, "cofhEnergy"),
            // The same for 1.12.2's Redstone Flux library (cofh.redstoneflux.api / .impl, a separate mod "redstoneflux" that Thermal Expansion,
            // Thermal Dynamics, Mekanism, ... need): re-implemented in the 1.12.2 shim, so the library jar itself is not loaded.
            new Bridge("redstoneflux", "cofh/redstoneflux/", null, "cofhEnergy"),
            // 1.12.2 coremods still call MixinBooter's public API when NeoForge supplies the mixin engine.
            new Bridge(null, "zone/rong/mixinbooter/", null, "mixinbooter"),
            // GTNH Mixins' API (IEarlyMixinLoader, ILateMixinLoader, the mixin/transformer catalogues): 90+ GTNH mods implement it. The library is an
            // engine mod (engine-mods.tsv) the layer never loads, so the API is kept in the 1.7.10 shim and the mods link and load without it.
            new Bridge(null, "com/gtnewhorizon/gtnhmixins/", null, "gtnhmixins"),
            // Interfaces and annotations that engine mods (Angelica, Hodgepodge) export for other mods to implement; the engine mods are never loaded.
            new Bridge(null, "com/gtnewhorizons/angelica/api/", null, "angelica"),
            new Bridge(null, "com/mitchej123/hodgepodge/textures/", null, "hodgepodge")),
            dev.modding.legacyconnector.loader.compat.CompatLibraryBridges.BRIDGES.stream()).toList();

    /** One row of {@code engine-mods.tsv}: a mod that only makes sense on its own engine (see {@link #engineMods()}). */
    public record EngineMod(String id, Set<String> versions, List<String> names, String replacement, String reason) {}

    /**
     * Mods that only make sense on their own engine or launcher (performance/bug-fix patches, ID extenders, mixin loaders, profilers, renderer
     * replacements). They are not translated; the report says why. Client-side conveniences (Inventory Tweaks, JourneyMap, Custom Main Menu, ...)
     * are loaded like any other legacy mod. Source of truth is the resource {@code legacyconnector/engine-mods.tsv}, which the compatibility
     * tooling (tools/compat/engine_mods.py) reads too, so the site and the game agree. Keys are lower-case legacy mod ids.
     */
    private static final java.util.Map<String, EngineMod> ENGINE_MODS = loadEngineMods();

    private static java.util.Map<String, EngineMod> loadEngineMods() {
        java.util.Map<String, EngineMod> out = new java.util.LinkedHashMap<>();
        try (java.io.InputStream in = LibraryBridges.class.getResourceAsStream("/legacyconnector/engine-mods.tsv")) {
            if (in == null) throw new IllegalStateException("engine-mods.tsv is missing from the loader");
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] c = line.split("\t", -1);
                if (c.length < 5) continue;
                String id = c[0].trim().toLowerCase(Locale.ROOT);
                List<String> names = c[2].isBlank() ? List.of() : List.of(c[2].split("\\|"));
                out.put(id, new EngineMod(id, Set.of(c[1].trim().split(",")), names, c[3].trim(), c[4].trim()));
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return java.util.Collections.unmodifiableMap(out);
    }

    /** The engine-only mods table (lower-case mod id to row). */
    public static java.util.Map<String, EngineMod> engineMods() {
        return ENGINE_MODS;
    }

    /** The row for a legacy mod id of a jar of the given Minecraft version ("1.7.10", "1.20.1", ...), or null. */
    /** The engine-mod entry whose id or one of whose names is {@code name} (case ignored), or null. */
    static EngineMod engineModNamed(String name) {
        String key = name.toLowerCase(Locale.ROOT).replace(" ", "");
        EngineMod m = ENGINE_MODS.get(key);
        if (m != null) return m;
        for (EngineMod e : ENGINE_MODS.values()) {
            for (String n : e.names()) if (n.toLowerCase(Locale.ROOT).replace(" ", "").equals(key)) return e;
        }
        return null;
    }

    static EngineMod engineMod(String legacyId, LegacyJar jar) {
        EngineMod m = ENGINE_MODS.get(legacyId.toLowerCase(Locale.ROOT));
        if (m == null) return null;
        if (jar.version != null && m.versions().contains(jar.version.id())) return m;
        return jar.sourceVersion != null && m.versions().contains(jar.sourceVersion.id()) ? m : null;
    }

    /** Legacy mod ids (lower case) the pack maker switched off with {@code mods.skip} in config/legacyconnector.properties. */
    private static volatile Set<String> userSkips = Set.of();
    /** Modern mod ids of the mods folder, kept for the 1.20.1 library jars that a native 1.21.1 build replaces ({@link NativeLibraries1201}); empty when 1.20.1 support is off. */
    private static volatile Set<String> installedModern = Set.of();

    /**
     * Forge 1.20.1 support is experimental but on by default (it does nothing unless a Forge 1.20.1 jar is installed):
     * {@code experimental.forge1201=false} (config) or {@code -Dlegacyconnector.forge1201=false} turns it off.
     */
    static boolean forge1201On(Path modsDir) {
        String prop = LoaderFlags.FORGE1201.get();
        if (prop != null && !prop.isBlank()) return Boolean.parseBoolean(prop.trim());
        return !"false".equalsIgnoreCase(readConfig(modsDir).getProperty("experimental.forge1201", "true").trim());
    }

    /** {@code experimental.forge1201.softlink} (default on): references to 1.21.1 symbols that do not exist become stand-ins that throw when executed. */
    static boolean forge1201SoftLinkOn(Path modsDir) {
        String prop = LoaderFlags.FORGE1201_SOFTLINK.get();
        if (prop != null && !prop.isBlank()) return Boolean.parseBoolean(prop.trim());
        return !"false".equalsIgnoreCase(readConfig(modsDir).getProperty("experimental.forge1201.softlink", "true").trim());
    }

    private static volatile Set<String> lastModern = Set.of();

    /** Modern mod ids of the mods folder seen by the last {@link #active} call, whatever the 1.20.1 setting. */
    public static Set<String> seenModernIds() {
        return lastModern;
    }

    /** Modern mod ids of the mods folder seen by the last {@link #active} call. */
    public static Set<String> installedModernIds() {
        return installedModern;
    }
    /** {@code mods.alias.<id> = <other id>}: a dependency on the first id is treated as one on the second (lower case keys). */
    private static volatile java.util.Map<String, String> userAliases = java.util.Map.of();

    /** Reads {@code mods.skip = id, id} and {@code mods.alias.<id> = <id>} (called when the config is read at startup). */
    static void applyUserConfig(Properties config) {
        Set<String> skips = new HashSet<>();
        for (String id : config.getProperty("mods.skip", "").split(",")) {
            if (!id.isBlank()) skips.add(id.trim().toLowerCase(Locale.ROOT));
        }
        java.util.Map<String, String> aliases = new java.util.HashMap<>();
        for (String key : config.stringPropertyNames()) {
            if (key.startsWith("mods.alias.") && key.length() > "mods.alias.".length() && !config.getProperty(key).isBlank()) {
                aliases.put(key.substring("mods.alias.".length()).trim().toLowerCase(Locale.ROOT), config.getProperty(key).trim());
            }
        }
        userSkips = Set.copyOf(skips);
        userAliases = java.util.Map.copyOf(aliases);
    }

    /** Adds {@code mods.alias.<legacyId> = <nativeId>} unless the pack maker already chose another target for that id. */
    public static synchronized void addDefaultAlias(String legacyId, String nativeId) {
        java.util.Map<String, String> merged = new java.util.HashMap<>(userAliases);
        merged.putIfAbsent(legacyId.toLowerCase(Locale.ROOT), nativeId);
        userAliases = java.util.Map.copyOf(merged);
    }

    /** The id a dependency on {@code legacyId} is satisfied by, after the pack maker's {@code mods.alias.*} (the id itself when none). */
    public static String alias(String legacyId) {
        String other = userAliases.get(legacyId.toLowerCase(Locale.ROOT));
        return other != null ? other : legacyId;
    }

    /** Lower-case ids of the engine-only mods that are never loaded: a dependency on one of them counts as satisfied. */
    public static Set<String> obsoleteIds() {
        return ENGINE_MODS.keySet();
    }

    /** Engine-mod jars a loading mod requires: hosted as plain libraries (see {@link #hostEngineLibraries}). */
    private static final Set<LegacyJar> HOSTED_ENGINE_LIBRARIES = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /**
     * An engine mod that a mod of the set declares as a required dependency ({@code required-after:...}) is hosted as a library: its classes,
     * API and {@code @Mod} load, so the dependent mod links and its calls into it run, while everything that patches the game stays off: its
     * coremod plugin and transformers, its mixin configs, its tweaker and its access transformer. Repeated until no new jar joins (a hosted
     * library's own required dependencies count). Returns the jars hosted this way, each noted and logged.
     */
    public static synchronized List<LegacyJar> hostEngineLibraries(List<LegacyJar> legacy) {
        HOSTED_ENGINE_LIBRARIES.clear();
        Set<String> wanted = new java.util.HashSet<>();
        List<LegacyJar> hosted = new ArrayList<>();
        boolean grew = true;
        while (grew) {
            grew = false;
            for (LegacyJar j : legacy) {
                if (obsoleteReason(j) != null) continue;
                for (LegacyModDecl m : j.mods) {
                    for (LegacyDependencies.Dep d : LegacyDependencies.parse(m.dependencies)) {
                        if (d.required()) wanted.add(d.id().toLowerCase(Locale.ROOT));
                    }
                }
            }
            for (LegacyJar j : legacy) {
                if (HOSTED_ENGINE_LIBRARIES.contains(j) || engineReason(j) == null || userSkipped(j)) continue;
                if (modIds(j).stream().noneMatch(id -> wanted.contains(id.toLowerCase(Locale.ROOT)))) continue;
                List<String> off = new ArrayList<>();
                if (j.coreModClass != null && !j.coreModClass.isBlank()) off.add("coremod " + j.coreModClass);
                if (j.mixinConfigs != null && !j.mixinConfigs.isBlank()) off.add("mixins " + j.mixinConfigs);
                if (j.tweakClass != null && !j.tweakClass.isBlank()) off.add("tweaker " + j.tweakClass);
                if (j.accessTransformer != null && !j.accessTransformer.isBlank()) off.add("access transformer " + j.accessTransformer);
                j.coreModClass = null;
                j.coreModContainsMod = false;
                j.mixinConfigs = null;
                j.tweakClass = null;
                j.accessTransformer = null;
                String note = "engine mod hosted as a library because a mod requires it: its classes and API load, its game patches stay off"
                        + (off.isEmpty() ? "" : " (" + String.join(", ", off) + ")");
                j.notes.add(note);
                HOSTED_ENGINE_LIBRARIES.add(j);
                hosted.add(j);
                grew = true;
            }
        }
        return hosted;
    }

    private static boolean userSkipped(LegacyJar jar) {
        Set<String> skips = userSkips;
        return jar.hasMods() && !skips.isEmpty() && jar.mods.stream().allMatch(m -> skips.contains(m.legacyId.toLowerCase(Locale.ROOT)));
    }

    /**
     * The jar's mod ids: its {@code @Mod} ids, or for a coremod with no {@code @Mod} class the ids of its mcmod.info, which FML gave the
     * coremod's mod container (an engine mod built that way is on the list by that id).
     */
    private static List<String> modIds(LegacyJar jar) {
        if (jar.hasMods()) return jar.mods.stream().map(m -> m.legacyId).toList();
        if (jar.coreModClass != null && !jar.coreModClass.isBlank()) return jar.containerModIds;
        return List.of();
    }

    /** The engine-mod reason when every mod of the jar is on the engine list, else null. */
    private static String engineReason(LegacyJar jar) {
        String reason = null;
        for (String id : modIds(jar)) {
            EngineMod e = engineMod(id, jar);
            if (e == null) return null;
            reason = e.reason();
        }
        return reason;
    }

    /** Why a legacy jar is obsolete on 1.21.1 (all its mods are on the list) or switched off by the pack maker, or null. */
    public static String obsoleteReason(LegacyJar jar) {
        if (HOSTED_ENGINE_LIBRARIES.contains(jar)) return null;
        if (userSkipped(jar)) return "switched off with mods.skip in config/legacyconnector.properties";
        return engineReason(jar);
    }

    private LibraryBridges() {}

    /**
     * Bridges whose modern mod is present in {@code modsDir} (or forced with -Dlegacyconnector.bridges=baubles,...),
     * minus those switched off with {@code bridges.<name>.enabled = false} in config/legacyconnector.properties; the
     * legacy library of a disabled bridge is then translated and loaded as usual.
     */
    public static List<Bridge> active(Path modsDir) {
        Set<String> modern = modernModIds(modsDir);
        installedModern = forge1201On(modsDir) ? modern : Set.of();
        lastModern = modern;
        Properties config = readConfig(modsDir);
        applyUserConfig(config);
        String forced = LoaderFlags.BRIDGES.get("").toLowerCase(Locale.ROOT);
        List<Bridge> out = new ArrayList<>();
        // a real Baubles in a version folder (mods/1.12.2/, where jars that bundle Mixin must go) counts as well: otherwise the bridge
        // stood in for it without Curios and every player got an empty Baubles inventory in place of Baubles' own slots
        boolean realBaubles = hasJarNamed(modsDir, "baubles") || hasJarNamed(modsDir.resolve("1.7.10"), "baubles")
                || hasJarNamed(modsDir.resolve("1.12.2"), "baubles");
        // only a legacy CodeChickenLib counts: packs like ATM10 ship the modern one (CodeChickenLib-1.21.1-...), which legacy code cannot
        // use. A 1.12.2 one counts too (CodeChickenLib-1.12.2-3.2.3.358-universal.jar): without it, mods built on the real library
        // (a BakingVertexBuffer passed where a BufferBuilder is expected) linked against the synthesized stand-in and failed to verify
        boolean realCcl = hasLegacyJarNamed(modsDir, "codechickenlib") || hasJarNamed(modsDir.resolve("1.7.10"), "codechickenlib")
                || hasJarNamed(modsDir.resolve("1.12.2"), "codechickenlib")
                // 1.6.4 / 1.5.2: CodeChickenCore's DepLoader downloaded CodeChickenLib into mods/<minecraft version>/
                || hasJarNamed(modsDir.resolve("1.6.4"), "codechickenlib") || hasJarNamed(modsDir.resolve("1.5.2"), "codechickenlib");
        for (Bridge b : KNOWN) {
            if (!enabled(config, b)) continue;
            if ("codechicken/lib/".equals(b.apiRoot) && realCcl) continue;
            // Baubles API shaded into other mods (Extra Utilities) with neither Baubles nor Curios: the shim's own API still
            // gives mods an inventory instead of the shaded one's null.
            if ("baubles".equals(b.configKey) && !realBaubles && !modern.contains("curios")) {
                out.add(b);
                continue;
            }
            if (b.modernModId == null || modern.contains(b.modernModId)
                    || b.legacyModId != null && forced.contains(b.legacyModId.toLowerCase(Locale.ROOT))) out.add(b);
        }
        return out;
    }

    /** True if a jar in the mods folder starts with {@code prefix} and names a legacy Minecraft version (case-insensitive). */
    private static boolean hasLegacyJarNamed(Path modsDir, String prefix) {
        if (!Files.isDirectory(modsDir)) return false;
        try (Stream<Path> files = Files.list(modsDir)) {
            return files.map(f -> f.getFileName().toString().toLowerCase(Locale.ROOT))
                    .anyMatch(n -> n.startsWith(prefix) && (n.contains("1.7.10") || n.contains("1.12.2") || n.contains("1.6.4")
                            || n.contains("1.5.2") || n.contains("1.4.7")) && n.endsWith(".jar"));
        } catch (IOException e) {
            return false;
        }
    }

    /** True if a jar in the mods folder has a file name starting with {@code prefix} (case-insensitive). */
    private static boolean hasJarNamed(Path modsDir, String prefix) {
        if (!Files.isDirectory(modsDir)) return false;
        try (Stream<Path> files = Files.list(modsDir)) {
            return files.anyMatch(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(prefix)
                    && f.toString().endsWith(".jar"));
        } catch (IOException e) {
            return false;
        }
    }

    static Properties readConfig(Path modsDir) {
        Properties p = new Properties();
        Path file = modsDir.resolveSibling("config").resolve("legacyconnector.properties");
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file)) {
                p.load(r);
            } catch (IOException | RuntimeException ignored) {
                // unreadable config: every bridge stays enabled
            }
        }
        return p;
    }

    private static boolean enabled(Properties config, Bridge b) {
        return !"false".equalsIgnoreCase(config.getProperty("bridges." + b.configKey + ".enabled", "true").trim());
    }

    /**
     * The ids of the native mods in the folder. Only {@code [[mods]]} tables count: a dependency table (often an optional one) names a mod that may
     * not be installed at all, and counting it switched on the bridge to it (a legacy mod was told CraftTweaker is loaded and failed on its classes).
     */
    static Set<String> modernModIds(Path modsDir) {
        Set<String> ids = new HashSet<>();
        java.util.Map<String, Path> jarById = new java.util.HashMap<>();
        if (!Files.isDirectory(modsDir)) return ids;
        try (Stream<Path> files = Files.list(modsDir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".jar")).toList()) {
                try (ZipFile zip = new ZipFile(p.toFile())) {
                    if (LegacyApiProviders.keptOut(p)) continue;
                    ZipEntry e = zip.getEntry("META-INF/mods.toml");
                    if (e == null) {
                        nestedModIds(zip, ids);
                        continue;
                    }
                    try (InputStream in = zip.getInputStream(e)) {
                        for (String id : StandIns.declaredModIds(new String(in.readAllBytes(), StandardCharsets.UTF_8))) {
                            ids.add(id);
                            jarById.putIfAbsent(id, p);
                        }
                    }
                    nestedModIds(zip, ids);
                } catch (IOException | RuntimeException ignored) {
                    // not a readable jar; FML reports it
                }
            }
        } catch (IOException ignored) {
            // no mods folder access
        }
        nativeJarById = java.util.Map.copyOf(jarById);
        NATIVE_ASSETS.clear();
        return ids;
    }

    /** The top-level native jar declaring each modern mod id (a mod nested in another jar's {@code META-INF/jarjar/} is not listed). */
    private static volatile java.util.Map<String, Path> nativeJarById = java.util.Map.of();
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Set<String>>> NATIVE_ASSETS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The {@code assets/<id>/} entry names of the top-level native jar that declares mod {@code id}, or null when no such jar is known (a nested mod)
     * or it cannot be read. A side-by-side 1.20.1 copy keeps the asset files its native build lacks (addons' models parent them).
     */
    public static Set<String> nativeAssetPaths(String id) {
        Path jar = nativeJarById.get(id);
        if (jar == null) return null;
        return NATIVE_ASSETS.computeIfAbsent(id, k -> {
            String prefix = "assets/" + k + "/";
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                Set<String> out = new HashSet<>();
                zip.stream().map(ZipEntry::getName).filter(n -> n.startsWith(prefix) && !n.endsWith("/")).forEach(out::add);
                return java.util.Optional.of(Set.copyOf(out));
            } catch (IOException | RuntimeException e) {
                return java.util.Optional.empty();
            }
        }).orElse(null);
    }

    /** The answer to a recorded {@code native-assets} question: a digest of the native jar's asset paths for that id ("-" when unknown). */
    public static String nativeAssetsAnswer(String id) {
        Set<String> paths = nativeAssetPaths(id);
        if (paths == null) return "-";
        java.util.List<String> sorted = new java.util.ArrayList<>(paths);
        java.util.Collections.sort(sorted);
        return Integer.toHexString(String.join("\n", sorted).hashCode()) + "/" + sorted.size();
    }

    /** The mods a native jar carries in {@code META-INF/jarjar/}: FML loads them too. */
    private static void nestedModIds(ZipFile zip, Set<String> ids) throws IOException {
        for (ZipEntry nested : zip.stream().filter(n -> n.getName().startsWith("META-INF/jarjar/") && n.getName().endsWith(".jar")).toList()) {
            try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(zip.getInputStream(nested))) {
                for (ZipEntry n; (n = in.getNextEntry()) != null;) {
                    if (!n.getName().equals("META-INF/mods.toml")) continue;
                    ids.addAll(StandIns.declaredModIds(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
                    break;
                }
            }
        }
    }

    /** True if this legacy jar is the library a bridge replaces (it declares the bridged mod id). */
    public static Bridge replacing(LegacyJar jar, List<Bridge> active) {
        return bridgedBy(jar, active);
    }

    /** The active bridge (an outdated library mapped onto its modern equivalent: JEI, Patchouli, Curios...) that replaces this jar, if any. */
    public static Bridge bridgedBy(LegacyJar jar, List<Bridge> active) {
        for (Bridge b : active) {
            for (LegacyModDecl m : jar.mods) if (b.legacyModId != null && m.legacyId.equalsIgnoreCase(b.legacyModId)) return b;
            if (b.legacyModId != null && jar.mods.isEmpty() && jar.containerModIds.stream().anyMatch(id -> id.equalsIgnoreCase(b.legacyModId))) return b;
        }
        return null;
    }
}

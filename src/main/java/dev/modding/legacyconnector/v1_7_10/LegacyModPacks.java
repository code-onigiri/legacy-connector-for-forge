package dev.modding.legacyconnector.v1_7_10;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import legacyconnector.v1_7_10.cpw.mods.fml.common.Loader;
import legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer;
import legacyconnector.v1_7_10.net.minecraft.client.resources.IResourcePack;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.event.AddPackFindersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The packs legacy mods supply through {@code ModContainer.getCustomResourcePackClass()}. FML built a mod's pack from that
 * class instead of a plain one over its jar; mods use it to serve assets that are not in the jar (Fisk's Heroes serves the
 * sound files and sounds.json it downloads). The jar's own assets are already in the game, translated, so this pack serves
 * only what a custom pack has beyond them. It cannot list folders (legacy packs cannot either), so it serves files by name:
 * sounds.json, sounds and textures that are asked for by name. Packs mods add while running (see
 * {@code LegacyResourcePacks}) are served here as well, whole.
 */
public final class LegacyModPacks extends AbstractPackResources {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ModPacks");
    /** Custom pack and the plain pack over the same jar, by container, kept across reloads. */
    private static final Map<ModContainer, IResourcePack[]> PACKS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Containers a mod added with {@code FMLCommonHandler.addModToResourcePack} (scripted mods): their whole source is served. */
    private static final List<ModContainer> ADDED = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Serves the assets of {@code container}'s source (a jar or folder), as FML's {@code addModToResourcePack} did. */
    public static void mcc$addContainer(ModContainer container) {
        if (container != null && !ADDED.contains(container)) ADDED.add(container);
    }

    private LegacyModPacks(String id) {
        super(id, true);
    }

    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Pack.ResourcesSupplier supplier = LegacyModPacks::new;
        Pack pack = Pack.readMetaAndCreate("legacyconnector_mod_packs",
                Component.literal("Legacy Connector: legacy mod packs"),
                true, supplier, PackType.CLIENT_RESOURCES, Pack.Position.BOTTOM, PackSource.BUILT_IN);
        if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
    }

    /** Each container's custom pack (and the plain one over its jar), made on first use. */
    private static List<IResourcePack[]> packs() {
        // asked for every texture a mod looks for, and the mod list is made anew each time: kept while the set of mods stays the same
        List<Object> mods;
        try {
            mods = List.of(Loader.instance().getLoaderState(), dev.modding.legacyconnector.core.LegacyMods.all().size(), ADDED.size());
        } catch (RuntimeException | LinkageError e) {
            return findPacks();
        }
        Found found = FOUND;
        if (found == null || !found.mods.equals(mods)) FOUND = found = new Found(mods, findPacks());
        return found.packs;
    }

    private record Found(List<Object> mods, List<IResourcePack[]> packs) {}

    private static volatile Found FOUND;

    private static List<IResourcePack[]> findPacks() {
        List<IResourcePack[]> out = new ArrayList<>();
        List<ModContainer> containers;
        try {
            containers = Loader.instance().getModList();
        } catch (RuntimeException | LinkageError e) {
            return out;
        }
        for (ModContainer container : containers) {
            Class<?> cls;
            try {
                cls = container.getCustomResourcePackClass();
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (cls == null || cls == legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFileResourcePack.class
                    || cls == legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFolderResourcePack.class) continue;
            IResourcePack[] pair = PACKS.computeIfAbsent(container, c -> {
                try {
                    IResourcePack custom = (IResourcePack) cls.getConstructor(ModContainer.class).newInstance(c);
                    IResourcePack plain = c.getSource() == null ? null : c.getSource().isDirectory()
                            ? new legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFolderResourcePack(c)
                            : new legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFileResourcePack(c);
                    LOG.info("Serving the custom resource pack {} of {}", cls.getName(), c.getModId());
                    return new IResourcePack[] {custom, plain};
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    LOG.warn("The custom resource pack {} of {} could not be made: {}", cls.getName(), c.getModId(), e.toString());
                    return new IResourcePack[0];
                }
            });
            if (pair.length == 2) out.add(pair);
        }
        for (ModContainer container : ADDED) {
            IResourcePack[] pair = PACKS.computeIfAbsent(container, c -> {
                if (c.getSource() == null) return new IResourcePack[0];
                IResourcePack plain = c.getSource().isDirectory() ? new legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFolderResourcePack(c)
                        : new legacyconnector.v1_7_10.cpw.mods.fml.client.FMLFileResourcePack(c);
                return new IResourcePack[] {plain, null};
            });
            if (pair.length == 2) out.add(pair);
        }
        return out;
    }

    /**
     * The custom pack of a legacy mod that has {@code location} when the plain pack over the mod's jar does not (a file the mod serves
     * itself: Fisk's Heroes serves its HeroPacks' assets this way), or null. 1.7.10 kept these packs in the game's resource packs, so
     * legacy lookups found such files too.
     */
    public static IResourcePack customPackWith(legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation location) {
        for (IResourcePack[] pair : packs()) {
            try {
                if (pair[1] == null || !pair[0].resourceExists(location) || pair[1].resourceExists(location)) continue;
                return pair[0];
            } catch (RuntimeException | LinkageError e) {
                // a broken pack serves nothing
            }
        }
        return null;
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length == 1 && elements[0].equals(PACK_META)) {
            int format = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
            byte[] meta = ("{\"pack\":{\"pack_format\":" + format + ",\"description\":\"Legacy mods' own packs\"}}").getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(meta);
        }
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) return null;
        var legacy = new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation(location.getNamespace(), location.getPath());
        for (IResourcePack[] pair : packs()) {
            try {
                if (!pair[0].resourceExists(legacy) || pair[1] != null && pair[1].resourceExists(legacy)) continue;
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            return serve(pair[0], legacy, location);
        }
        // packs mods added at run time (reloadResourcePack, Minecraft.defaultResourcePacks), newest first
        List<IResourcePack> added = dev.modding.legacyconnector.v1_7_10.client.LegacyResourcePacks.injected();
        for (int i = added.size() - 1; i >= 0; i--) {
            try {
                if (added.get(i).resourceExists(legacy)) return serve(added.get(i), legacy, location);
            } catch (RuntimeException | LinkageError ignored) {
                // a broken pack serves nothing
            }
        }
        return null;
    }

    private static IoSupplier<InputStream> serve(IResourcePack pack, legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation legacy, ResourceLocation location) {
        boolean sounds = location.getPath().equals("sounds.json");
        return () -> {
            InputStream in = pack.getInputStream(legacy);
            if (in == null) throw new IOException("No " + location);
            if (!sounds) return in;
            try (in) {
                return new ByteArrayInputStream(convertSounds(in.readAllBytes(), location.getNamespace()));
            }
        };
    }

    /**
     * As the loader converts the sounds.json in mod jars: a sound named without a domain was the file's own domain's in
     * 1.7.10 (the modern game reads it as minecraft's), and "category" is gone.
     */
    static byte[] convertSounds(byte[] data, String namespace) {
        try {
            var root = com.google.gson.JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : root.entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                var event = e.getValue().getAsJsonObject();
                event.remove("category");
                if (!(event.get("sounds") instanceof com.google.gson.JsonArray list)) continue;
                for (int i = 0; i < list.size(); i++) {
                    var sound = list.get(i);
                    if (sound.isJsonPrimitive()) {
                        list.set(i, new com.google.gson.JsonPrimitive(withDomain(sound.getAsString(), namespace)));
                    } else if (sound instanceof com.google.gson.JsonObject o && o.has("name")) {
                        o.addProperty("name", withDomain(o.get("name").getAsString(), namespace));
                    }
                }
            }
            return root.toString().getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            return data;
        }
    }

    private static String withDomain(String name, String namespace) {
        return name.indexOf(':') < 0 ? namespace + ":" + name : name;
    }

    /**
     * The game only plays sound files it found by listing {@code sounds/}, and stitches into its atlases the textures it found by
     * listing their folders. A legacy pack cannot list, but its sounds.json names its sound files, and the icons mods registered name
     * their textures, so those are listed with their .mcmeta (the ones only these packs have: Fisk's Heroes' HeroPack suit icons).
     */
    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES) return;
        if (path.equals("textures") || path.startsWith("textures/")) {
            listIcons(type, namespace, path, output);
            return;
        }
        if (!(path.equals("sounds") || path.startsWith("sounds/"))) return;
        IoSupplier<InputStream> json = getResource(type, new ResourceLocation(namespace, "sounds.json"));
        if (json == null) return;
        com.google.gson.JsonObject root;
        try (InputStream in = json.get()) {
            root = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return;
        }
        Set<String> listed = new HashSet<>();
        for (var e : root.entrySet()) {
            if (!(e.getValue() instanceof com.google.gson.JsonObject event) || !(event.get("sounds") instanceof com.google.gson.JsonArray list)) continue;
            for (var sound : list) {
                String name = sound.isJsonPrimitive() ? sound.getAsString()
                        : sound instanceof com.google.gson.JsonObject o && o.has("name") && !"event".equals(o.has("type") ? o.get("type").getAsString() : "") ? o.get("name").getAsString() : null;
                ResourceLocation id = name == null ? null : ResourceLocation.tryParse(name);
                if (id == null || !id.getNamespace().equals(namespace)) continue;
                ResourceLocation file = id.withPath(p -> "sounds/" + p + ".ogg");
                if (!file.getPath().startsWith(path) || !listed.add(file.getPath())) continue;
                IoSupplier<InputStream> data = getResource(type, file);
                if (data != null) output.accept(file, data);
            }
        }
    }

    private void listIcons(PackType type, String namespace, String path, ResourceOutput output) {
        Set<String> listed = new HashSet<>();
        for (String id : legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap.mcc$spriteIds()) {
            int colon = id.indexOf(':');
            if (!id.substring(0, colon).equals(namespace)) continue;
            ResourceLocation file = ResourceLocation.tryBuild(namespace, "textures/" + id.substring(colon + 1) + ".png");
            if (file == null || !file.getPath().startsWith(path + "/") || !listed.add(file.getPath())) continue;
            IoSupplier<InputStream> data = getResource(type, file);
            if (data == null) continue;
            output.accept(file, data);
            // the game takes a texture's animation only from a listed .mcmeta beside it
            ResourceLocation meta = file.withSuffix(".mcmeta");
            IoSupplier<InputStream> animation = getResource(type, meta);
            if (animation != null) output.accept(meta, animation);
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        Set<String> out = new HashSet<>();
        if (type != PackType.CLIENT_RESOURCES) return out;
        for (IResourcePack[] pair : packs()) {
            try {
                Set<?> domains = pair[0].getResourceDomains();
                if (domains != null) for (Object d : domains) {
                    if (d instanceof String s && ResourceLocation.isValidNamespace(s)) out.add(s);
                }
            } catch (RuntimeException | LinkageError ignored) {
                // a broken pack serves nothing
            }
        }
        for (String d : dev.modding.legacyconnector.v1_7_10.client.LegacyResourcePacks.domains()) {
            if (ResourceLocation.isValidNamespace(d)) out.add(d);
        }
        return out;
    }

    @Override
    public void close() {
    }
}

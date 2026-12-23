package legacyconnector.v1_12_2.net.minecraft.client.renderer.texture;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import dev.modding.legacyconnector.v1_12_2.client.Sprites1122;

/**
 * The 1.12.2 block atlas as legacy code sees it: a registry of sprites by name. The modern block atlas does the stitching
 * (registered sprites become atlas sources, see {@link Sprites1122}); after it is built every sprite held here is synchronized with
 * its modern counterpart. Binding {@link #LOCATION_BLOCKS_TEXTURE} binds the modern block atlas.
 */
@net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
public class TextureMap extends AbstractTexture implements ITickableTextureObject {
    public static final ResourceLocation LOCATION_MISSING_TEXTURE = new ResourceLocation("missingno");
    public static final ResourceLocation LOCATION_BLOCKS_TEXTURE = new ResourceLocation("textures/atlas/blocks.png");
    private static TextureMap blocks;

    protected final List<TextureAtlasSprite> listAnimatedSprites = Lists.newArrayList();
    protected final Map<String, TextureAtlasSprite> mapRegisteredSprites = Maps.newHashMap();
    /** Sprite objects a later registration under the same name replaced; legacy code may still hold them, so they are placed too. */
    private final java.util.List<TextureAtlasSprite> superseded = new java.util.ArrayList<>();
    private boolean registeringSprites;
    protected final Map<String, TextureAtlasSprite> mapUploadedSprites = Maps.newHashMap();
    protected final String basePath;
    protected final ITextureMapPopulator iTextureMapPopulator;
    protected int mipmapLevels;
    protected final TextureAtlasSprite missingImage = new TextureAtlasSprite("missingno");

    public TextureMap(String basePathIn) {
        this(basePathIn, null);
    }

    public TextureMap(String basePathIn, boolean skipFirst) {
        this(basePathIn, null, skipFirst);
    }

    public TextureMap(String basePathIn, ITextureMapPopulator iconCreatorIn) {
        this(basePathIn, iconCreatorIn, false);
    }

    public TextureMap(String basePathIn, ITextureMapPopulator iconCreatorIn, boolean skipFirst) {
        basePath = basePathIn;
        iTextureMapPopulator = iconCreatorIn;
    }

    /** The block atlas (Minecraft.getTextureMapBlocks()). */
    public static synchronized TextureMap mcc$blocks() {
        if (blocks == null) blocks = new TextureMap("textures");
        return blocks;
    }

    protected void initMissingImage() {
        missingImage.mcc$sync(Sprites1122.sprite("missingno"));
    }

    /** The modern atlas is loaded by the game; legacy code that asks to load this map only gets its populator run. */
    @Override
    public void loadTexture(IResourceManager resourceManager) throws IOException {
        if (iTextureMapPopulator != null) loadSprites(resourceManager, iTextureMapPopulator);
    }

    public void loadSprites(IResourceManager resourceManager, ITextureMapPopulator iconCreatorIn) {
        mapRegisteredSprites.clear();
        superseded.clear();
        iconCreatorIn.registerSprites(this);
        initMissingImage();
    }

    public void loadTextureAtlas(IResourceManager resourceManager) {
        mcc$synchronize();
    }

    public ResourceLocation getResourceLocation(ResourceLocation location, int level) {
        return level == 0 ? new ResourceLocation(location.getNamespace(), String.format("%s/%s%s", basePath, location.getPath(), ".png"))
                : new ResourceLocation(location.getNamespace(), String.format("%s/mipmaps/%s.%d%s", basePath, location.getPath(), level, ".png"));
    }

    private ResourceLocation getResourceLocation(TextureAtlasSprite sprite) {
        return getResourceLocation(new ResourceLocation(sprite.getIconName()), 0);
    }

    /**
     * The sprite of a name: the registered one, or one made on demand showing the modern sprite of that name (the missing texture's if
     * the atlas has none).
     */
    public TextureAtlasSprite getAtlasSprite(String iconName) {
        TextureAtlasSprite sprite;
        synchronized (this) {
            sprite = mapUploadedSprites.get(iconName);
            if (sprite == null) sprite = mapRegisteredSprites.get(iconName);
            if (sprite == null) {
                if (iconName == null || iconName.equals("missingno")) return missingImage;
                sprite = new TextureAtlasSprite(iconName);
                mapUploadedSprites.put(iconName, sprite);
            }
        }
        sprite.mcc$modern();
        return sprite;
    }

    public void updateAnimations() {
    }

    public TextureAtlasSprite registerSprite(ResourceLocation location) {
        if (location == null) throw new IllegalArgumentException("Location cannot be null!");
        String name = location.toString();
        TextureAtlasSprite made = null;
        TextureAtlasSprite sprite;
        synchronized (this) {
            sprite = mapRegisteredSprites.get(name);
            if (sprite == null) {
                sprite = mapUploadedSprites.get(name);
                if (sprite == null) sprite = TextureAtlasSprite.makeAtlasSprite(location);
                mapRegisteredSprites.put(name, sprite);
                made = sprite; // newly registered: 1.12 made it here
            }
            Sprites1122.register(name);
        }
        if (made != null && dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.SPRITE_REGISTERED.listed()) dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.fire(dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b.SPRITE_REGISTERED, this, made); // coremod hook site (no-op unless listed)
        return sprite;
    }

    @Override
    public void tick() {
    }

    public void setMipmapLevels(int mipmapLevelsIn) {
        mipmapLevels = mipmapLevelsIn;
    }

    public TextureAtlasSprite getMissingSprite() {
        if (missingImage.getMaxU() == 0.0F) initMissingImage();
        return missingImage;
    }

    /** During Pre, Forge exposed only registrations from the current pass, even when an older atlas existed. */
    public void mcc$stitchPre(Runnable post) {
        synchronized (this) {
            for (TextureAtlasSprite sprite : mapRegisteredSprites.values()) if (!superseded.contains(sprite)) superseded.add(sprite);
            mapRegisteredSprites.clear();
            registeringSprites = true;
        }
        try {
            post.run();
        } finally {
            synchronized (this) { registeringSprites = false; }
        }
    }

    /**
     * Forge registered the sprites a sprite names in {@link TextureAtlasSprite#getDependencies} while it loaded the atlas, theirs included. Mods find
     * them by name later without having registered them (Construct's Armory tints the plain part texture of a material that has no texture of its own).
     */
    public void mcc$registerDependencies() {
        java.util.ArrayDeque<TextureAtlasSprite> open = new java.util.ArrayDeque<>(mcc$registeredSprites());
        while (!open.isEmpty()) {
            java.util.Collection<ResourceLocation> needed;
            try {
                needed = open.poll().getDependencies();
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (needed == null) continue;
            for (ResourceLocation location : needed) {
                if (location == null) continue;
                synchronized (this) {
                    if (mapRegisteredSprites.containsKey(location.toString())) continue;
                }
                open.add(registerSprite(location));
            }
        }
    }

    public TextureAtlasSprite getTextureExtry(String name) {
        synchronized (this) {
            TextureAtlasSprite sprite = mapRegisteredSprites.get(name);
            if (sprite != null || registeringSprites) return sprite;
            sprite = mapUploadedSprites.get(name);
            if (sprite != null) return sprite;
        }
        // a sprite the atlas has without a mod registering it: 1.12's atlas held the textures of every model and Forge stitched every fluid's
        // still and flowing texture, so mods find them by name (Techguns' tank gauges look up getFluid().getStill(): null, they drew nothing)
        if (name == null || name.isEmpty()) return null;
        var modern = dev.modding.legacyconnector.v1_12_2.client.Sprites1122.sprite(name);
        if (modern == null || modern.contents().name().equals(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation())) return null;
        return getAtlasSprite(name);
    }

    /** Adds a sprite object of the mod's own class (custom loaders): it is synchronized with the modern sprite of its name. */
    public boolean setTextureEntry(TextureAtlasSprite entry) {
        String name = entry.getIconName();
        synchronized (this) {
            TextureAtlasSprite existing = mapRegisteredSprites.get(name);
            if (existing == entry) return false;
            // Legacy models may still hold the first object after a later registration replaces it.
            if (existing != null && !superseded.contains(existing)) superseded.add(existing);
            mapRegisteredSprites.put(name, entry);
        }
        Sprites1122.register(name);
        return true;
    }

    /** The sprites mods registered (registerSprite, setTextureEntry), for generating those that make their own pixels. */
    public synchronized List<TextureAtlasSprite> mcc$registeredSprites() {
        return new java.util.ArrayList<>(mapRegisteredSprites.values());
    }

    public String getBasePath() {
        return basePath;
    }

    public int getMipmapLevels() {
        return mipmapLevels;
    }

    @Override
    public int getGlTextureId() {
        var atlas = Sprites1122.blockAtlas();
        return atlas == null ? 0 : atlas.getId();
    }

    @Override
    public void deleteGlTexture() {
    }

    /** The legacy sprite of a modern block-atlas sprite (named by the modern id), synchronized with it. */
    public TextureAtlasSprite mcc$spriteOf(net.minecraft.client.renderer.texture.TextureAtlasSprite modern) {
        String name = modern.contents().name().toString();
        TextureAtlasSprite sprite;
        synchronized (this) {
            sprite = mapUploadedSprites.get(name);
            if (sprite == null) sprite = mapRegisteredSprites.get(name);
            if (sprite == null) {
                sprite = new TextureAtlasSprite(name);
                mapUploadedSprites.put(name, sprite);
            }
        }
        if (sprite.mcc$modernIfSynced() != modern) sprite.mcc$sync(modern);
        return sprite;
    }

    /** After a modern atlas build: every sprite legacy code holds takes the position of its modern sprite. */
    public void mcc$synchronize() {
        var atlas = Sprites1122.blockAtlas();
        if (atlas == null) return;
        List<TextureAtlasSprite> sprites;
        synchronized (this) {
            sprites = new java.util.ArrayList<>(mapRegisteredSprites.values());
            sprites.addAll(mapUploadedSprites.values());
            sprites.addAll(superseded);
        }
        for (TextureAtlasSprite sprite : sprites) {
            try {
                sprite.mcc$sync(atlas.getSprite(Sprites1122.modernName(sprite.getIconName())));
            } catch (RuntimeException e) {
                dev.modding.legacyconnector.v1_12_2.client.RenderErrors1122.report("placing a legacy sprite", e);
            }
        }
        initMissingImage();
    }

    // ---- gap batch (kept together at the end)

    /** Phantom: the locations of the sprites loaded into the atlas (redirected to {@link #mcc$get$loadedSprites}). */
    @Deprecated
    public java.util.Set<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation> loadedSprites;

    public static java.util.Set<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation> mcc$get$loadedSprites(TextureMap t) {
        java.util.Set<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation> out = new java.util.LinkedHashSet<>();
        for (String name : t.mapUploadedSprites.keySet()) out.add(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(name));
        for (String name : t.mapRegisteredSprites.keySet()) out.add(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(name));
        return out;
    }
}

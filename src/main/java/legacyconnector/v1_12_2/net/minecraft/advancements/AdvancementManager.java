package legacyconnector.v1_12_2.net.minecraft.advancements;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** The server's advancements: a view over the modern server advancement manager. */
public class AdvancementManager {
    public static final AdvancementManager INSTANCE = new AdvancementManager();
    /** 1.12's Gson of advancement files: builders, text components and their styles, enums by lower-case name. */
    public static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder()
            .registerTypeHierarchyAdapter(Advancement.Builder.class, (com.google.gson.JsonDeserializer<Advancement.Builder>) (json, type, context) ->
                    Advancement.Builder.deserialize(legacyconnector.v1_12_2.net.minecraft.util.JsonUtils.getJsonObject(json, "advancement"), context))
            .registerTypeHierarchyAdapter(legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent.class,
                    new legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent.Serializer())
            .registerTypeHierarchyAdapter(legacyconnector.v1_12_2.net.minecraft.util.text.Style.class,
                    new legacyconnector.v1_12_2.net.minecraft.util.text.Style.Serializer())
            .registerTypeAdapterFactory(new legacyconnector.v1_12_2.net.minecraft.util.EnumTypeAdapterFactory())
            .create();

    /**
     * What mods reach by reflection to reload the advancement list (Animania adds its own in WorldEvent.Load: it empties the list, reads
     * the built-in ones and its jars', and loads them all again). The reload does not touch the game's data-driven advancements: this list
     * is a detached stand-in, and the mod's reflective calls below change nothing.
     */
    private static final AdvancementList ADVANCEMENT_LIST = new AdvancementList();
    private boolean hasErrored;

    public AdvancementManager() {
    }

    /** {@code loadCustomAdvancements}: the advancement files of the advancements folder (the data packs' ones are the game's own). */
    private java.util.Map<ResourceLocation, Object> loadCustomAdvancements() {
        return new java.util.HashMap<>();
    }

    /** {@code loadBuiltInAdvancements}: the jar's own advancements (the game loads them from the data packs). */
    private void loadBuiltInAdvancements(java.util.Map<ResourceLocation, Object> into) {
    }

    /** 1.12's constructor (the advancements folder): the data pack ones of the server are used, not this folder. */
    public AdvancementManager(java.io.File advancementsFolder) {
    }

    private static net.minecraft.server.ServerAdvancementManager mcc$modern() {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getAdvancements();
    }

    public Advancement getAdvancement(ResourceLocation id) {
        var modern = mcc$modern();
        return modern == null || id == null ? null : Advancement.mcc$of(modern.getAdvancement(id.mcc$modern()));
    }

    public Iterable<Advancement> getAdvancements() {
        var modern = mcc$modern();
        java.util.List<Advancement> out = new java.util.ArrayList<>();
        if (modern != null) for (var h : modern.getAllAdvancements()) out.add(Advancement.mcc$of(h));
        return out;
    }

    public void reload() {
    }

    public boolean isLoaded() {
        return mcc$modern() != null;
    }
}

package dev.modding.legacyconnector.v1_12_2.advancement;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.advancements.Advancement;
import legacyconnector.v1_12_2.net.minecraft.advancements.DisplayInfo;
import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionInstance;
import legacyconnector.v1_12_2.net.minecraft.advancements.critereon.AbstractCriterionInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Advancements 1.12.2 mods build in code ({@code new Advancement.Builder(...)}) or read with 1.12's Gson, and hand the game while it loads its
 * advancements (the coremod hook "advancements about to be built"). Each builder is written back as the 1.12 JSON 1.12's deserializers would read into it
 * and converted like the advancement files of the mods' jars ({@link AdvancementConverter1122}):
 * <ul>
 * <li>a criterion of a vanilla trigger keeps its conditions as the 1.12 JSON of the instance (its constructor or deserializer kept them);</li>
 * <li>a criterion of a mod's own trigger becomes {@code legacyconnector:legacy} with a reference to the instance the mod built, which the mod's trigger
 * is given when the player's advancements start listening ({@link LegacyTrigger1122}): no JSON round trip of the mod's own classes;</li>
 * <li>the display object the mod gave (a subclass of DisplayInfo of its own, with its own data) is what the legacy view of the loaded advancement
 * returns ({@link Advancement#getDisplay});</li>
 * <li>rewards are 1.20.1's own (the legacy rewards wrap them).</li>
 * </ul>
 * Each load of the advancements starts over ({@link #reset}).
 */
public final class BuiltAdvancements1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Advancements1122");
    /** The key of a criterion's reference to the instance a mod built, in the conditions of {@code legacyconnector:legacy}. */
    public static final String REF = "legacyconnector:instance";
    private static final Map<String, ICriterionInstance> INSTANCES = new ConcurrentHashMap<>();
    private static final Map<String, DisplayInfo> DISPLAYS = new ConcurrentHashMap<>();
    /** The displays the server sent (a dedicated server's mod displays, read on the client through the coremod hook), by id. */
    private static final Map<String, DisplayInfo> RECEIVED = new ConcurrentHashMap<>();

    private BuiltAdvancements1122() {}

    /** A new load of the advancements: the instances and displays of the previous one are dropped. */
    public static void reset() {
        INSTANCES.clear();
        DISPLAYS.clear();
    }

    /** The criterion instance a mod built, by the reference its converted criterion carries, or null. */
    public static ICriterionInstance instance(String ref) {
        return ref == null ? null : INSTANCES.get(ref);
    }

    /** The display object a mod gave the advancement of this id when it built it, or null. */
    public static DisplayInfo display(String id) {
        if (id == null) return null;
        DisplayInfo own = DISPLAYS.isEmpty() ? null : DISPLAYS.get(id);
        return own != null || RECEIVED.isEmpty() ? own : RECEIVED.get(id);
    }

    /** The mods' own displays of this load, by id (what the server sends the clients). */
    public static Map<String, DisplayInfo> displays() {
        return java.util.Collections.unmodifiableMap(DISPLAYS);
    }

    /** The displays the server sent replace the ones received before. */
    public static void received(Map<String, DisplayInfo> displays) {
        RECEIVED.clear();
        RECEIVED.putAll(displays);
    }

    /** The modern JSON of a builder a mod handed over for the advancement {@code id}, or null when it cannot be converted (logged). */
    public static JsonObject toModern(String id, Advancement.Builder builder) {
        try {
            JsonObject legacy = builder.mcc$source() != null ? builder.mcc$source() : legacyJson(id, builder);
            JsonObject modern = convert(legacy, Advancements1122.RESOLVER);
            if (builder.mcc$source() == null && builder.mcc$rewards() != null) {
                var rewards = builder.mcc$rewards().mcc$modern().serializeToJson();
                if (rewards.isJsonObject() && rewards.getAsJsonObject().size() > 0) modern.add("rewards", rewards);
            }
            if (builder.mcc$source() == null && builder.mcc$display() != null && builder.mcc$display().getClass() != DisplayInfo.class) {
                DISPLAYS.put(id, builder.mcc$display());
            }
            return modern;
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Cannot load the advancement {} a 1.12.2 mod built: {}", id, e.toString());
            return null;
        }
    }

    /** The 1.12 JSON of a builder a mod built in code. */
    static JsonObject legacyJson(String id, Advancement.Builder builder) {
        JsonObject out = new JsonObject();
        var parent = builder.mcc$parentId();
        if (parent != null) out.addProperty("parent", parent.toString());
        if (builder.mcc$display() != null) out.add("display", display(builder.mcc$display()));
        JsonObject criteria = new JsonObject();
        var given = builder.mcc$givenCriteria();
        if (given != null) {
            for (var e : given.entrySet()) {
                ICriterionInstance instance = e.getValue() == null ? null : e.getValue().getCriterionInstance();
                criteria.add(e.getKey(), criterion(id + "#" + e.getKey(), instance));
            }
        }
        String[][] requirements = builder.mcc$requirements();
        // 1.12's constructor took requirements naming no criterion (a negated "!name" a coremod's completion hook reads): 1.20.1 needs every name to be
        // a criterion, so each such name is one that is never met
        if (requirements != null) {
            for (String[] group : requirements) {
                for (String name : group) {
                    if (name != null && !criteria.has(name)) {
                        JsonObject never = new JsonObject();
                        never.addProperty("trigger", "minecraft:impossible");
                        criteria.add(name, never);
                    }
                }
            }
        }
        out.add("criteria", criteria);
        if (requirements != null && requirements.length > 0) {
            JsonArray groups = new JsonArray();
            for (String[] group : requirements) {
                JsonArray g = new JsonArray();
                for (String name : group) g.add(name);
                groups.add(g);
            }
            out.add("requirements", groups);
        }
        return out;
    }

    /**
     * One criterion: a vanilla trigger's instance by its 1.12 conditions; a mod's trigger by a reference to the instance (registered here) and the
     * trigger's id.
     */
    static JsonObject criterion(String ref, ICriterionInstance instance) {
        JsonObject out = new JsonObject();
        if (instance == null || instance.getId() == null) {
            out.addProperty("trigger", "minecraft:impossible");
            return out;
        }
        String trigger = instance.getId().toString();
        out.addProperty("trigger", trigger);
        // a mod's subclass of a vanilla instance (its own test) keeps its instance where the trigger's own listeners decide the criterion
        boolean own = !instance.getClass().getName().startsWith("legacyconnector.v1_12_2.net.minecraft.");
        if (own && instance.getId().getNamespace().equals("minecraft") && !keepsListeners(trigger)) {
            LOG.warn("The criterion {} is a {} of a mod; 1.20.1's {} trigger decides it by the vanilla conditions, without the mod's own test",
                    ref, instance.getClass().getName(), trigger);
        }
        if (instance.getId().getNamespace().equals("minecraft") && !(own && keepsListeners(trigger))) {
            JsonObject conditions = instance instanceof AbstractCriterionInstance a && a.mcc$conditions != null ? a.mcc$conditions : new JsonObject();
            out.add("conditions", conditions);
        } else {
            INSTANCES.put(ref, instance);
            JsonObject conditions = new JsonObject();
            conditions.addProperty(REF, ref);
            out.add("conditions", conditions);
        }
        return out;
    }

    /** Whether the shim's vanilla trigger keeps legacy listeners and the modern trigger's firing asks them (a mod's own instance can be used). */
    static boolean keepsListeners(String trigger) {
        return trigger.equals("minecraft:inventory_changed") || trigger.equals("minecraft:placed_block") || trigger.equals("minecraft:enter_block");
    }

    /**
     * The modern JSON of a builder's 1.12 JSON: converted, then each criterion that carries a mod's own instance of a vanilla trigger is the legacy
     * trigger with the reference (the converter would read the vanilla conditions).
     */
    static JsonObject convert(JsonObject legacy, AdvancementConverter1122.Resolver resolver) {
        JsonObject modern = AdvancementConverter1122.convert(legacy, resolver).json;
        if (legacy.has("criteria") && modern.has("criteria")) {
            JsonObject out = modern.getAsJsonObject("criteria");
            for (var e : legacy.getAsJsonObject("criteria").entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                JsonObject c = e.getValue().getAsJsonObject();
                String trigger = c.has("trigger") ? c.get("trigger").getAsString() : "";
                if (!trigger.startsWith("minecraft:") || AdvancementConverter1122.wrapsLegacy(trigger) || !c.has("conditions")
                        || !c.getAsJsonObject("conditions").has(REF)) continue;
                JsonObject wrapped = new JsonObject();
                wrapped.addProperty("trigger", trigger);
                wrapped.add("conditions", c.getAsJsonObject("conditions"));
                JsonObject criterion = new JsonObject();
                criterion.addProperty("trigger", AdvancementConverter1122.LEGACY_TRIGGER);
                criterion.add("conditions", wrapped);
                out.add(e.getKey(), criterion);
            }
        }
        return modern;
    }

    /** 1.12's JSON of a display. */
    static JsonObject display(DisplayInfo d) {
        JsonObject out = new JsonObject();
        JsonObject icon = new JsonObject();
        var stack = d.getIcon();
        if (stack != null && stack.getItem() != null) {
            String item = LegacyJson1122.name(stack.getItem());
            if (item != null) icon.addProperty("item", item);
            if (stack.getMetadata() != 0) icon.addProperty("data", stack.getMetadata());
        }
        out.add("icon", icon);
        out.add("title", text(d.getTitle()));
        out.add("description", text(d.getDescription()));
        if (d.getFrame() != null) out.addProperty("frame", d.getFrame().getName());
        if (d.getBackground() != null) out.addProperty("background", d.getBackground().toString());
        out.addProperty("show_toast", d.shouldShowToast());
        out.addProperty("announce_to_chat", d.shouldAnnounceToChat());
        out.addProperty("hidden", d.isHidden());
        return out;
    }

    private static JsonElement text(legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent c) {
        return c == null ? new com.google.gson.JsonPrimitive("") : legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent.Serializer.mcc$toTree(c);
    }
}

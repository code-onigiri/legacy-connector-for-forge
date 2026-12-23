package legacyconnector.v1_12_2.net.minecraft.advancements;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * An advancement: a view over the modern 1.20.1 {@link net.minecraft.advancements.Advancement}, or one a mod built itself.
 */
public class Advancement {
    private final net.minecraft.advancements.Advancement holder;
    private final ResourceLocation id;
    private final Advancement parent;
    private final DisplayInfo display;
    private final AdvancementRewards rewards;
    private final java.util.Map<String, Criterion> criteria;
    private final String[][] requirements;

    public Advancement(net.minecraft.advancements.Advancement holder) {
        this.holder = holder;
        this.id = null;
        this.parent = null;
        this.display = null;
        this.rewards = null;
        this.criteria = null;
        this.requirements = null;
    }

    /** 1.12's constructor (id, parent, display, rewards, criteria by name, requirements). */
    public Advancement(ResourceLocation id, Advancement parent, DisplayInfo display, AdvancementRewards rewards, java.util.Map<String, Criterion> criteria,
            String[][] requirements) {
        this.holder = null;
        this.id = id;
        this.parent = parent;
        this.display = display;
        this.rewards = rewards;
        this.criteria = criteria == null ? java.util.Map.of() : criteria;
        this.requirements = requirements == null ? new String[0][] : requirements;
    }

    public String[][] getRequirements() {
        if (holder == null) return requirements;
        return holder.getRequirements();
    }

    public static Advancement mcc$of(net.minecraft.advancements.Advancement holder) {
        return holder == null ? null : new Advancement(holder);
    }

    public net.minecraft.advancements.Advancement mcc$modern() {
        return holder;
    }

    public ResourceLocation getId() {
        if (holder == null) return id;
        return new ResourceLocation(holder.getId().getNamespace(), holder.getId().getPath());
    }

    public Advancement getParent() {
        if (holder == null) return parent;
        return mcc$of(holder.getParent());
    }

    public Iterable<Advancement> getChildren() {
        java.util.List<Advancement> out = new java.util.ArrayList<>();
        if (holder == null) return out;
        for (var child : holder.getChildren()) out.add(mcc$of(child));
        return out;
    }

    public java.util.Map<String, Criterion> getCriteria() {
        if (holder == null) return criteria;
        java.util.Map<String, Criterion> out = new java.util.LinkedHashMap<>();
        holder.getCriteria().forEach((name, c) -> out.put(name, Criterion.mcc$of(c)));
        return out;
    }

    public AdvancementRewards getRewards() {
        if (holder == null) return rewards;
        return new AdvancementRewards(holder.getRewards());
    }

    public int getRequirementCount() {
        if (holder == null) return requirements.length;
        return holder.getMaxCriteraRequired();
    }

    public legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent getDisplayText() {
        if (holder == null) {
            return new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString(display != null && display.getTitle() != null
                    ? display.getTitle().getUnformattedText() : String.valueOf(id));
        }
        return new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString(holder.getChatComponent().getString());
    }

    public DisplayInfo getDisplay() {
        if (holder == null) return display;
        return DisplayInfo.mcc$of(holder.getDisplay());
    }

    /**
     * 1.12's advancement builder: parent, display, rewards, criteria and requirements, before the advancement is made. Mods build them in code or read
     * them from 1.12 JSON ({@link AdvancementManager#GSON}); the layer gives the ones the game is loading as views of their files and loads the ones a mod
     * puts in their place (the coremod hook "advancements about to be built") as converted 1.12 advancements.
     */
    public static class Builder {
        private ResourceLocation parentId;
        private Advancement parent;
        private final DisplayInfo display;
        private final AdvancementRewards rewards;
        private java.util.Map<String, Criterion> criteria;
        private final String[][] requirements;
        /** The 1.12 JSON this builder was read from, or null. */
        private com.google.gson.JsonObject mcc$source;
        /** The (modern) file this builder is a view of, while the game loads it, or null. */
        private com.google.gson.JsonElement mcc$file;

        public Builder(ResourceLocation parentIdIn, DisplayInfo displayIn, AdvancementRewards rewardsIn, java.util.Map<String, Criterion> criteriaIn,
                String[][] requirementsIn) {
            this.parentId = parentIdIn;
            this.display = displayIn;
            this.rewards = rewardsIn == null ? AdvancementRewards.EMPTY : rewardsIn;
            this.criteria = criteriaIn;
            this.requirements = requirementsIn;
        }

        /** A builder of 1.12 JSON (its parts are read when asked). */
        public static Builder mcc$read(com.google.gson.JsonObject json) {
            ResourceLocation parent = json.has("parent") && json.get("parent").isJsonPrimitive() ? new ResourceLocation(json.get("parent").getAsString()) : null;
            Builder b = new Builder(parent, null, AdvancementRewards.EMPTY, null, null);
            b.mcc$source = json;
            return b;
        }

        /** The view of a file the game is loading (modern JSON). */
        public static Builder mcc$view(com.google.gson.JsonElement file) {
            ResourceLocation parent = null;
            if (file != null && file.isJsonObject() && file.getAsJsonObject().has("parent") && file.getAsJsonObject().get("parent").isJsonPrimitive()) {
                parent = new ResourceLocation(file.getAsJsonObject().get("parent").getAsString());
            }
            Builder b = new Builder(parent, null, AdvancementRewards.EMPTY, null, null);
            b.mcc$file = file;
            return b;
        }

        public static Builder deserialize(com.google.gson.JsonObject json, com.google.gson.JsonDeserializationContext context) {
            return mcc$read(json);
        }

        /**
         * The builder of 1.12's network form: parent id, display, the criteria's names (the server keeps what they ask for) and the requirement groups;
         * the first two follow a flag telling whether they are there.
         */
        public static Builder readFrom(legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer buf) throws java.io.IOException {
            ResourceLocation parent = buf.readBoolean() ? buf.readResourceLocation() : null;
            DisplayInfo shown = buf.readBoolean() ? DisplayInfo.read(buf) : null;
            java.util.Map<String, Criterion> named = new java.util.LinkedHashMap<>();
            for (int left = buf.readVarInt(); left > 0; left--) named.put(buf.readString(32767), new Criterion());
            // lists, not arrays of the announced size: a broken packet must not allocate what it merely claims
            java.util.List<String[]> groups = new java.util.ArrayList<>();
            for (int left = buf.readVarInt(); left > 0; left--) {
                java.util.List<String> group = new java.util.ArrayList<>();
                for (int names = buf.readVarInt(); names > 0; names--) group.add(buf.readString(32767));
                groups.add(group.toArray(new String[0]));
            }
            return new Builder(parent, shown, AdvancementRewards.EMPTY, named, groups.toArray(new String[0][]));
        }

        /** Looks the parent up by its id: false when it has a parent id that names nothing. */
        public boolean resolveParent(java.util.function.Function<ResourceLocation, Advancement> lookup) {
            if (parentId == null) return true;
            if (parent == null) parent = lookup.apply(parentId);
            return parent != null;
        }

        public Advancement build(ResourceLocation id) {
            return new Advancement(id, parent, display, rewards, getCriteria(), requirements);
        }

        /** The criteria by name: a mod's own, or read from the 1.12 JSON through the triggers' deserializers. */
        public java.util.Map<String, Criterion> getCriteria() {
            if (criteria != null) return criteria;
            java.util.Map<String, Criterion> out = new java.util.LinkedHashMap<>();
            com.google.gson.JsonObject json = mcc$source != null ? mcc$source : mcc$file != null && mcc$file.isJsonObject() ? mcc$file.getAsJsonObject() : null;
            if (json != null && json.has("criteria") && json.get("criteria").isJsonObject()) {
                for (var e : json.getAsJsonObject("criteria").entrySet()) {
                    if (!e.getValue().isJsonObject()) continue;
                    var c = e.getValue().getAsJsonObject();
                    String trigger = c.has("trigger") ? c.get("trigger").getAsString() : "impossible";
                    ICriterionInstance instance = null;
                    var known = CriteriaTriggers.get(new ResourceLocation(trigger));
                    if (known != null && mcc$source != null) {
                        try {
                            instance = known.deserializeInstance(c.has("conditions") ? c.getAsJsonObject("conditions") : new com.google.gson.JsonObject(), null);
                        } catch (RuntimeException ignored) {
                            // a condition the trigger cannot read: the criterion keeps its trigger only
                        }
                    }
                    out.put(e.getKey(), new Criterion(instance != null ? instance
                            : new legacyconnector.v1_12_2.net.minecraft.advancements.critereon.AbstractCriterionInstance(new ResourceLocation(trigger))));
                }
            }
            criteria = out;
            return out;
        }

        public ResourceLocation mcc$parentId() {
            return parentId != null ? parentId : parent == null ? null : parent.getId();
        }

        public DisplayInfo mcc$display() {
            return display;
        }

        public AdvancementRewards mcc$rewards() {
            return rewards;
        }

        public String[][] mcc$requirements() {
            return requirements;
        }

        /** The criteria a mod gave the constructor (null for a builder of JSON). */
        public java.util.Map<String, Criterion> mcc$givenCriteria() {
            return mcc$source != null || mcc$file != null ? null : criteria;
        }

        public com.google.gson.JsonObject mcc$source() {
            return mcc$source;
        }

        public com.google.gson.JsonElement mcc$file() {
            return mcc$file;
        }

        @Override
        public String toString() {
            return "Task Advancement{parentId=" + mcc$parentId() + ", display=" + display + ", rewards=" + rewards + ", criteria=" + criteria + '}';
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Advancement a && java.util.Objects.equals(a.getId(), getId());
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hashCode(getId());
    }

    @Override
    public String toString() {
        return "SimpleAdvancement{id=" + getId() + '}';
    }
}

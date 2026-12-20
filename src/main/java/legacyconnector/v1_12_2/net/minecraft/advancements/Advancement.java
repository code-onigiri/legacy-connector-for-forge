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

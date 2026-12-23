package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionInstance;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** The base of mods' criterion instances: it only knows its trigger's id. */
public class AbstractCriterionInstance implements ICriterionInstance {
    private final ResourceLocation criterion;

    public AbstractCriterionInstance(ResourceLocation criterionIn) {
        this.criterion = criterionIn;
    }

    /**
     * The 1.12 conditions JSON of a vanilla trigger's instance: the JSON it was read from, or what its 1.12 constructor was given (an advancement a mod
     * builds in code is written back as 1.12 JSON and converted like the mods' files). Null for mods' own instances (not a 1.12 member).
     */
    public com.google.gson.JsonObject mcc$conditions;

    /** Sets {@link #mcc$conditions} (not a 1.12 member). */
    public AbstractCriterionInstance mcc$with(com.google.gson.JsonObject conditions) {
        this.mcc$conditions = conditions == null ? new com.google.gson.JsonObject() : conditions;
        return this;
    }

    @Override
    public ResourceLocation getId() {
        return criterion;
    }

    @Override
    public String toString() {
        return "AbstractCriterionInstance{criterion=" + criterion + '}';
    }
}

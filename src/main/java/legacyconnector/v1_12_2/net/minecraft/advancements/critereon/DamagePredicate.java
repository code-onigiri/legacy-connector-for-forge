package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** A damage condition of the hurt triggers: amount dealt and taken, the attacking entity, whether a shield blocked it and its kind. */
public class DamagePredicate {
    public static final DamagePredicate ANY = new DamagePredicate();
    private final MinMaxBounds dealt;
    private final MinMaxBounds taken;
    private final EntityPredicate sourceEntity;
    private final Boolean blocked;
    private final DamageSourcePredicate type;

    public DamagePredicate() {
        this(MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED, EntityPredicate.ANY, null, DamageSourcePredicate.ANY);
    }

    public DamagePredicate(MinMaxBounds dealt, MinMaxBounds taken, EntityPredicate sourceEntity, Boolean blocked, DamageSourcePredicate type) {
        this.dealt = dealt == null ? MinMaxBounds.UNBOUNDED : dealt;
        this.taken = taken == null ? MinMaxBounds.UNBOUNDED : taken;
        this.sourceEntity = sourceEntity == null ? EntityPredicate.ANY : sourceEntity;
        this.blocked = blocked;
        this.type = type == null ? DamageSourcePredicate.ANY : type;
    }

    public boolean test(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player, legacyconnector.v1_12_2.net.minecraft.util.DamageSource source,
            float dealtIn, float takenIn, boolean blockedIn) {
        if (this == ANY) return true;
        if (!dealt.test(dealtIn) || !taken.test(takenIn)) return false;
        if (source == null || !sourceEntity.test(player, source.getTrueSource())) return false;
        if (blocked != null && blocked != blockedIn) return false;
        return type.test(player, source);
    }

    public static DamagePredicate deserialize(JsonElement element) {
        if (element == null || element.isJsonNull()) return ANY;
        JsonObject o = element.getAsJsonObject();
        return new DamagePredicate(MinMaxBounds.deserialize(o.get("dealt")), MinMaxBounds.deserialize(o.get("taken")),
                EntityPredicate.deserialize(o.get("source_entity")), o.has("blocked") ? o.get("blocked").getAsBoolean() : null,
                DamageSourcePredicate.deserialize(o.get("type")));
    }

    /** 1.12's JSON of this condition, JSON null for any damage. */
    public JsonElement mcc$json() {
        if (this == ANY) return com.google.gson.JsonNull.INSTANCE;
        return dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.obj("dealt", dealt, "taken", taken, "source_entity", sourceEntity, "blocked", blocked, "type", type);
    }
}

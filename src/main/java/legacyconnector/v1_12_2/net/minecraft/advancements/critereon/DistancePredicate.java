package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** A distance condition: per axis, horizontal and absolute ranges (1.12's advancement predicate). */
public class DistancePredicate {
    public static final DistancePredicate ANY = new DistancePredicate(MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED,
            MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED);
    private final MinMaxBounds x;
    private final MinMaxBounds y;
    private final MinMaxBounds z;
    private final MinMaxBounds horizontal;
    private final MinMaxBounds absolute;

    public DistancePredicate(MinMaxBounds x, MinMaxBounds y, MinMaxBounds z, MinMaxBounds horizontal, MinMaxBounds absolute) {
        this.x = x == null ? MinMaxBounds.UNBOUNDED : x;
        this.y = y == null ? MinMaxBounds.UNBOUNDED : y;
        this.z = z == null ? MinMaxBounds.UNBOUNDED : z;
        this.horizontal = horizontal == null ? MinMaxBounds.UNBOUNDED : horizontal;
        this.absolute = absolute == null ? MinMaxBounds.UNBOUNDED : absolute;
    }

    public boolean test(double x1, double y1, double z1, double x2, double y2, double z2) {
        float dx = (float) (x1 - x2), dy = (float) (y1 - y2), dz = (float) (z1 - z2);
        if (!x.test(Math.abs(dx)) || !y.test(Math.abs(dy)) || !z.test(Math.abs(dz))) return false;
        return horizontal.testSquare((double) (dx * dx + dz * dz)) && absolute.testSquare((double) (dx * dx + dy * dy + dz * dz));
    }

    public static DistancePredicate deserialize(JsonElement element) {
        if (element == null || element.isJsonNull()) return ANY;
        JsonObject o = element.getAsJsonObject();
        return new DistancePredicate(MinMaxBounds.deserialize(o.get("x")), MinMaxBounds.deserialize(o.get("y")), MinMaxBounds.deserialize(o.get("z")),
                MinMaxBounds.deserialize(o.get("horizontal")), MinMaxBounds.deserialize(o.get("absolute")));
    }

    /** 1.12's JSON of this condition, JSON null for any distance. */
    public JsonElement mcc$json() {
        if (this == ANY) return com.google.gson.JsonNull.INSTANCE;
        JsonObject o = dev.modding.legacyconnector.v1_12_2.advancement.LegacyJson1122.obj("x", x, "y", y, "z", z, "horizontal", horizontal, "absolute", absolute);
        return o.size() == 0 ? com.google.gson.JsonNull.INSTANCE : o;
    }

    /** The ranges by name, as {@link EntityPredicate} keeps them (unbounded ones left out). */
    java.util.Map<String, MinMaxBounds> mcc$bounds() {
        java.util.Map<String, MinMaxBounds> out = new java.util.LinkedHashMap<>();
        if (x != MinMaxBounds.UNBOUNDED) out.put("x", x);
        if (y != MinMaxBounds.UNBOUNDED) out.put("y", y);
        if (z != MinMaxBounds.UNBOUNDED) out.put("z", z);
        if (horizontal != MinMaxBounds.UNBOUNDED) out.put("horizontal", horizontal);
        if (absolute != MinMaxBounds.UNBOUNDED) out.put("absolute", absolute);
        return out.isEmpty() ? null : out;
    }
}

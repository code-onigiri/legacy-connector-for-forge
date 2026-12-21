package dev.modding.legacyconnector.core.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The data pack form of an ingredient that accepts any of several legacy ingredients (an ore dictionary list, a list a mod's recipe holds). */
public final class IngredientAlternatives {
    private IngredientAlternatives() {}

    /**
     * Forge 1.20.1 reads a JSON array of ingredients (vanilla or custom typed objects) directly as a {@code CompoundIngredient}.
     * Null when there is no alternative.
     */
    public static JsonElement of(List<JsonElement> alternatives) {
        Set<JsonElement> flat = new LinkedHashSet<>();
        for (JsonElement alternative : alternatives) add(alternative, flat);
        if (flat.isEmpty()) return null;
        if (flat.size() == 1) return flat.iterator().next();
        JsonArray values = new JsonArray();
        flat.forEach(values::add);
        return values;
    }

    private static void add(JsonElement element, Set<JsonElement> into) {
        if (element == null) return;
        if (element.isJsonArray()) {
            for (JsonElement e : element.getAsJsonArray()) add(e, into);
        } else if (element.isJsonObject() && element.getAsJsonObject().has("children")
                && element.getAsJsonObject().get("children").isJsonArray()) {
            add(element.getAsJsonObject().get("children"), into);
        } else {
            into.add(element);
        }
    }
}

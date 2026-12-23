package legacyconnector.v1_12_2.net.minecraft.util;

import com.google.common.collect.ForwardingSet;
import com.google.common.collect.Sets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Set;

/** 1.11.2's set of names saved as a JSON array (1.12 removed it with the achievements): the progress of an exploration achievement. */
public class JsonSerializableSet extends ForwardingSet<String> implements IJsonSerializable {
    private final Set<String> underlyingSet = Sets.newHashSet();

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray()) add(e.getAsString());
        }
    }

    @Override
    public JsonElement getSerializableElement() {
        JsonArray array = new JsonArray();
        for (String s : this) array.add(new JsonPrimitive(s));
        return array;
    }

    @Override
    protected Set<String> delegate() {
        return underlyingSet;
    }
}

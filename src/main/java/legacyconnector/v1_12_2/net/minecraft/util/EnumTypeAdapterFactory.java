package legacyconnector.v1_12_2.net.minecraft.util;

import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** 1.12's Gson factory that reads and writes enum constants by their lower-case names ({@code "frame": "challenge"}). */
public class EnumTypeAdapterFactory implements TypeAdapterFactory {
    @Override
    @SuppressWarnings("unchecked")
    public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
        Class<T> raw = (Class<T>) type.getRawType();
        if (!raw.isEnum()) return null;
        Map<String, T> byName = new HashMap<>();
        for (T constant : raw.getEnumConstants()) byName.put(lowerCase(constant), constant);
        return new TypeAdapter<T>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                if (value == null) out.nullValue();
                else out.value(lowerCase(value));
            }

            @Override
            public T read(JsonReader in) throws IOException {
                if (in.peek() == JsonToken.NULL) {
                    in.nextNull();
                    return null;
                }
                return byName.get(in.nextString());
            }
        };
    }

    private String lowerCase(Object constant) {
        return constant instanceof Enum<?> e ? e.name().toLowerCase(Locale.US) : constant.toString().toLowerCase(Locale.US);
    }
}

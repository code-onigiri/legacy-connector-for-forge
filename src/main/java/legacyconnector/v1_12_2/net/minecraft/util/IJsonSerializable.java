package legacyconnector.v1_12_2.net.minecraft.util;

/** A value that saves itself as JSON (1.11.2's statistic progress, e.g. the biomes a player explored). */
public interface IJsonSerializable {
    void fromJson(com.google.gson.JsonElement json);

    com.google.gson.JsonElement getSerializableElement();
}

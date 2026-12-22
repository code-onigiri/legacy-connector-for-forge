package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.modding.legacyconnector.core.glsl.FixedFunctionSource;
import dev.modding.legacyconnector.core.recipe.IngredientAlternatives;
import dev.modding.legacyconnector.core.tags.TagFiles;
import dev.modding.legacyconnector.core.util.ModScanAnnotations;
import dev.modding.legacyconnector.core.util.SrgReflect;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraftforge.fml.loading.moddiscovery.ModAnnotation;
import org.junit.jupiter.api.Test;

class Forge1201RuntimeRefactorTest {

    @Test
    void fixedFunctionShadersBindUvAndColorInBufferOrder() {
        for (var layout : List.of(List.of("Position", "UV0", "Color"), List.of("Position", "Color", "UV0"))) {
            String json = FixedFunctionSource.json("test:gui", FixedFunctionSource.Attributes.of(layout), layout);
            var attributes = com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("attributes");
            assertEquals(layout.indexOf("UV0"), attributes.asList().indexOf(new com.google.gson.JsonPrimitive("UV0")));
            assertEquals(layout.indexOf("Color"), attributes.asList().indexOf(new com.google.gson.JsonPrimitive("Color")));
        }
    }

    static class BaseSample {
        @SuppressWarnings("unused")
        private int secretValue = 42;
        @SuppressWarnings("unused")
        private String greet(int count) {
            return "hi:" + count;
        }
    }

    static class ChildSample extends BaseSample {
        @SuppressWarnings("unused")
        private String ownOnly(boolean flag) {
            return String.valueOf(flag);
        }
    }

    @Test
    void srgReflectCachesFieldsAndMethodsAcrossHierarchy() throws Exception {
        Field f1 = SrgReflect.field(ChildSample.class, "secretValue");
        Field f2 = SrgReflect.field(ChildSample.class, "secretValue");
        assertSame(f1, f2, "SrgReflect.field must cache resolved Field handles");

        ChildSample instance = new ChildSample();
        assertEquals(42, f1.getInt(instance));

        Method m1 = SrgReflect.method(ChildSample.class, "greet", int.class);
        Method m2 = SrgReflect.method(ChildSample.class, "greet", int.class);
        assertSame(m1, m2, "SrgReflect.method must cache resolved Method handles");
        assertEquals("hi:3", m1.invoke(instance, 3));

        assertTrue(SrgReflect.declaresMethod(ChildSample.class, BaseSample.class, "ownOnly", boolean.class));
        assertFalse(SrgReflect.declaresMethod(ChildSample.class, BaseSample.class, "greet", int.class));
    }

    @Test
    void modScanAnnotationsConvertsForgeEnumHoldersAndLists() {
        record LegacyEnum(String desc, String value) {}
        Map<String, Object> raw = Map.of(
                "side", new ModAnnotation.EnumHolder("Lcpw/mods/fml/relauncher/Side;", "CLIENT"),
                "list", List.of(new ModAnnotation.EnumHolder("Ltest/Kind;", "A"), "plain"));

        Map<String, Object> converted = ModScanAnnotations.convert(raw, LegacyEnum::new);
        assertEquals(new LegacyEnum("Lcpw/mods/fml/relauncher/Side;", "CLIENT"), converted.get("side"));
        assertEquals(List.of(new LegacyEnum("Ltest/Kind;", "A"), "plain"), converted.get("list"));
    }

    @Test
    void tagFilesWrites1201PluralTagDirectories() {
        Map<String, Supplier<byte[]>> pack = new LinkedHashMap<>();
        TagFiles.add(pack, "item", "c:ingots/copper", List.of("minecraft:copper_ingot"));
        TagFiles.add(pack, "block", "minecraft:enderman_holdable", List.of("minecraft:dirt"));
        TagFiles.add(pack, "fluid", "minecraft:water", List.of("minecraft:flowing_water"));
        TagFiles.add(pack, "entity_type", "c:bosses", List.of("minecraft:wither"));

        assertTrue(pack.containsKey("data/c/tags/items/ingots/copper.json"));
        assertTrue(pack.containsKey("data/minecraft/tags/blocks/enderman_holdable.json"));
        assertTrue(pack.containsKey("data/minecraft/tags/fluids/water.json"));
        assertTrue(pack.containsKey("data/c/tags/entity_types/bosses.json"));
        assertEquals(java.util.Set.of("minecraft:copper_ingot"), TagFiles.read(pack, "item", "c:ingots/copper"));
    }

    @Test
    void ingredientAlternativesEmitsForge1201JsonArrayEvenWithCustomIngredients() {
        JsonObject plain = new JsonObject();
        plain.addProperty("item", "minecraft:stick");

        JsonObject partialNbt = new JsonObject();
        partialNbt.addProperty("type", "forge:partial_nbt");
        partialNbt.addProperty("item", "minecraft:potion");
        partialNbt.addProperty("nbt", "{\"LegacyMeta\":1}");

        JsonElement combined = IngredientAlternatives.of(List.of(plain, partialNbt));
        assertNotNull(combined);
        assertTrue(combined.isJsonArray(), "Forge 1.20.1 expects a flat JsonArray CompoundIngredient, not neoforge:compound");
        JsonArray arr = combined.getAsJsonArray();
        assertEquals(2, arr.size());
        assertFalse(combined.toString().contains("neoforge:"), "Generated JSON must not contain neoforge: types");
    }
}

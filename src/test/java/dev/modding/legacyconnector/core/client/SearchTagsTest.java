package dev.modding.legacyconnector.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

public class SearchTagsTest {
    private static ResourceLocation tag(String path) {
        return new ResourceLocation("c", path);
    }

    private static Function<String, Stream<ResourceLocation>> tags(int count) {
        return e -> IntStream.range(0, count).mapToObj(i -> tag("t" + i));
    }

    private static List<ResourceLocation> indexed(int count, Function<String, Object> item, Function<String, Stream<ResourceLocation>> own) {
        return SearchTags.limit(tags(count), item, own).apply("stack").toList();
    }

    @Test
    void aSubtypeOfAnItemWithManyTagsHasItsOwnOnly() {
        assertEquals(List.of(tag("own")), indexed(5000, e -> "item", e -> Stream.of(tag("own"))));
    }

    @Test
    void anItemWithFewTagsKeepsThemAll() {
        assertEquals(SearchTags.MANY, indexed(SearchTags.MANY, e -> "item", e -> Stream.of(tag("own"))).size());
    }

    @Test
    void unknownSubtypesAreCappedAndOtherElementsLeftAlone() {
        assertEquals(SearchTags.MANY, indexed(5000, e -> "item", e -> null).size());
        assertEquals(5000, indexed(5000, e -> null, e -> null).size());
    }
}

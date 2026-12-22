package dev.modding.legacyconnector.core.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The tags the creative search indexes for each stack. All subtypes of a legacy item share one modern item and so all of its tags: a GregTech
 * item has thousands of both, and an index of each subtype under each tag did not fit into 9 GB. A subtype of such an item is indexed under the
 * tags of its own ore names, which is also what a search for a tag means.
 */
public final class SearchTags {
    /** An item with no more tags than this keeps the game's index. */
    static final int MANY = 64;

    private SearchTags() {}

    public static <T> Function<T, Stream<ResourceLocation>> limit(Function<T, Stream<ResourceLocation>> all) {
        return limit(all, e -> e instanceof ItemStack s && !s.isEmpty() ? s.getItem() : null, e -> ownTags((ItemStack) e));
    }

    /**
     * @param item the item an element is a subtype of; null for an element to leave alone
     * @param own the tags of the subtype itself; null when they are not known
     */
    static <T> Function<T, Stream<ResourceLocation>> limit(Function<T, Stream<ResourceLocation>> all, Function<T, Object> item,
            Function<T, Stream<ResourceLocation>> own) {
        Map<Object, Boolean> many = new ConcurrentHashMap<>(); // per index: tags change between two
        return element -> {
            Object key = item.apply(element);
            if (key == null || !many.computeIfAbsent(key, i -> all.apply(element).limit(MANY + 1L).count() > MANY)) return all.apply(element);
            Stream<ResourceLocation> mine = own.apply(element);
            return mine != null ? mine : all.apply(element).limit(MANY);
        };
    }

    /** The tags of the ore names a 1.7.10 stack is registered under itself; null for any other stack. */
    private static Stream<ResourceLocation> ownTags(ItemStack stack) {
        if (!(stack.getItem() instanceof dev.modding.legacyconnector.v1_7_10.adapter.LegacyItemHolder)) return null;
        var legacy = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        return legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary.mcc$ownNames(legacy).stream()
                .map(dev.modding.legacyconnector.v1_7_10.bridge.OreDictBridge::tagFor).distinct();
    }
}

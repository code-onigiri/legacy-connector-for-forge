package dev.modding.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

public class OreListTest {
    private static Set<Integer> changedBy(Consumer<ArrayList<String>> change) {
        Set<Integer> changed = new HashSet<>();
        OreList<String> list = new OreList<>(7, changed, new HashSet<>());
        list.register("a");
        list.register("b");
        assertEquals(Set.of(), changed);
        change.accept(list);
        return changed;
    }

    @Test
    void everyWayAModChangesTheSizeIsNoted() {
        List<Consumer<ArrayList<String>>> changes = List.of(
                l -> l.add("c"), l -> l.add(0, "c"), l -> l.addAll(List.of("c")), l -> l.addAll(0, List.of("c")),
                l -> l.remove(0), l -> l.remove("a"), l -> l.removeAll(List.of("a")), l -> l.retainAll(List.of("a")),
                l -> l.removeIf("a"::equals), ArrayList::clear, l -> l.subList(0, 1).clear(),
                l -> {
                    var it = l.iterator();
                    it.next();
                    it.remove();
                });
        for (int i = 0; i < changes.size(); i++) assertEquals(Set.of(7), changedBy(changes.get(i)), "change " + i);
    }

    @Test
    void aChangedListIsReadAgainAfterEveryChange() {
        Set<Integer> unread = new HashSet<>();
        OreList<String> list = new OreList<>(7, new HashSet<>(), unread);
        list.register("a");
        assertEquals(Set.of(), unread, "the dictionary indexes its own registrations itself");
        list.set(0, "b");
        assertEquals(Set.of(7), unread);
        unread.clear();
        list.register("c");
        assertEquals(Set.of(7), unread, "a registration into a list a mod changed before");
        unread.clear();
        list.remove("b");
        assertEquals(Set.of(7), unread);
    }

    @Test
    void readingIsNoChange() {
        assertEquals(Set.of(), changedBy(l -> {
            for (String s : l) s.length();
            new ArrayList<>(l);
        }));
    }
}

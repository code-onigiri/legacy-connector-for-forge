package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Every way a watch of a far chunk ends gives the player's ticket back, once. */
class FarChunkSetsTest {
    private static final long FAR = 1000;
    private static final long OTHER = 2000;

    /** One level: a ticket taken twice or given back without being held fails the test, as does a client told twice. */
    private static final class Level implements FarChunkSets.Game<String> {
        final FarChunkSets<String> sets = new FarChunkSets<>(this);
        final Set<String> tickets = new HashSet<>();
        final Set<String> kept = new HashSet<>();
        final Set<String> view = new HashSet<>();
        final Set<String> gone = new HashSet<>();
        final Set<Long> unready = new HashSet<>();
        final List<String> log = new ArrayList<>();

        private static String key(String player, long pos) {
            return player + "@" + pos;
        }

        @Override
        public boolean inView(String player, long pos) {
            return view.contains(key(player, pos));
        }

        @Override
        public boolean gone(String player) {
            return gone.contains(player);
        }

        @Override
        public void hold(String player, long pos) {
            assertTrue(tickets.add(key(player, pos)), "a second ticket for " + key(player, pos));
        }

        @Override
        public void free(String player, long pos) {
            assertTrue(tickets.remove(key(player, pos)), "no ticket to give back for " + key(player, pos));
        }

        @Override
        public void tell(String player, long pos, boolean keep) {
            assertTrue(keep ? kept.add(key(player, pos)) : kept.remove(key(player, pos)), key(player, pos));
        }

        @Override
        public void send(String player, long pos) {
            if (!unready.contains(pos)) log.add("send " + key(player, pos));
        }

        /** The game's drop asks whether the chunk is kept first ({@code ChunkMapExtraTrackingMixin}). */
        @Override
        public void forget(String player, long pos) {
            if (!sets.leftView(player, pos)) log.add("forget " + key(player, pos));
        }

        void enters(String player, long pos) {
            view.add(key(player, pos));
        }

        void leaves(String player, long pos) {
            view.remove(key(player, pos));
            forget(player, pos);
        }

        void nothingLeft() {
            assertEquals(Set.of(), tickets);
            assertEquals(Set.of(), kept);
        }
    }

    private final Level level = new Level();

    @Test
    void aWatchHoldsTheChunkUntilItIsTakenBack() {
        level.sets.watch("a", FAR);
        assertEquals(Set.of("a@1000"), level.tickets);
        assertTrue(level.sets.contains("a", FAR));
        level.sets.unwatch("a", FAR);
        level.sets.unwatch("a", FAR);
        level.nothingLeft();
        assertFalse(level.sets.contains("a", FAR));
        assertEquals(List.of("send a@1000", "forget a@1000"), level.log);
    }

    @Test
    void aSecondWatchOfTheChunkIsTheSameOne() {
        level.sets.watch("a", FAR);
        level.sets.watch("a", FAR);
        assertEquals(List.of("send a@1000"), level.log);
        assertEquals(Set.of("a"), level.sets.watched().keySet());
        assertEquals(1, level.sets.watched().get("a").size());
        level.sets.unwatch("a", FAR);
        level.nothingLeft();
        assertTrue(level.sets.watched().isEmpty());
        level.sets.watch("a", FAR); // and it can begin again
        assertEquals(1, level.tickets.size());
    }

    /** Whichever of the two goes first, and however: the other keeps its ticket until it goes. */
    @Test
    void twoWatchersHaveATicketEach() {
        List<java.util.function.BiConsumer<Level, String>> ends = List.of(
                (l, p) -> l.sets.unwatch(p, FAR),
                (l, p) -> l.sets.leave(p),
                (l, p) -> {
                    l.enters(p, FAR);
                    l.leaves(p, FAR);
                });
        for (var first : ends) {
            for (var second : ends) {
                for (String one : List.of("a", "b")) {
                    Level l = new Level();
                    l.sets.watch("a", FAR);
                    l.sets.watch("b", FAR);
                    assertEquals(Set.of("a@1000", "b@1000"), l.tickets);
                    String other = one.equals("a") ? "b" : "a";
                    first.accept(l, one);
                    assertEquals(Set.of(other + "@1000"), l.tickets);
                    assertEquals(Set.of(other + "@1000"), l.kept);
                    second.accept(l, other);
                    l.nothingLeft();
                }
            }
        }
    }

    @Test
    void aWatchEndsWhenTheChunkLeavesTheView() {
        level.sets.watch("a", FAR);
        level.enters("a", FAR);
        assertEquals(1, level.tickets.size());
        level.sets.watch("a", FAR);
        level.leaves("a", FAR);
        level.nothingLeft();
        assertEquals(List.of("send a@1000", "forget a@1000"), level.log);
        level.sets.unwatch("a", FAR);
        level.sets.leave("a");
        assertEquals(2, level.log.size(), "it is over");
    }

    @Test
    void takenBackInsideTheViewTheChunkStaysWithTheClient() {
        level.sets.watch("a", FAR);
        level.enters("a", FAR);
        level.sets.unwatch("a", FAR);
        level.nothingLeft();
        assertEquals(List.of("send a@1000"), level.log);
    }

    /** Logout, another level and a respawn all take the player out of the level's chunk map. */
    @Test
    void leavingTheLevelEndsEveryWatch() {
        level.sets.watch("a", FAR);
        level.sets.watch("a", OTHER);
        level.sets.watch("b", FAR);
        level.sets.leave("a");
        level.sets.leave("a");
        assertEquals(Set.of("b@1000"), level.tickets);
        assertEquals(2, level.log.stream().filter(l -> l.startsWith("forget a@")).count());
        level.sets.leave("b");
        level.nothingLeft();
    }

    /** Nothing would ever end it. */
    @Test
    void aPlayerWhoIsGoneWatchesNothing() {
        level.gone.add("a");
        level.sets.watch("a", FAR);
        level.nothingLeft();
        assertEquals(List.of(), level.log);
    }

    @Test
    void aChunkOfTheViewIsNotWatched() {
        level.enters("a", FAR);
        level.sets.watch("a", FAR);
        level.nothingLeft();
        assertFalse(level.sets.contains("a", FAR));
    }

    @Test
    void aChunkThatIsNotReadyIsSentWhenItIs() {
        level.unready.add(FAR);
        level.sets.watch("a", FAR);
        level.sets.watch("b", FAR);
        level.sets.watch("c", OTHER);
        level.enters("b", FAR);
        assertEquals(List.of("send c@2000"), level.log);
        level.unready.clear();
        level.sets.ready(FAR);
        assertEquals(List.of("send c@2000", "send a@1000"), level.log, "the game sends it to b");
    }

    @Test
    void aTrackedChunkStaysWhenItLeavesTheView() {
        level.sets.track("a", FAR);
        level.enters("a", FAR);
        level.leaves("a", FAR);
        assertTrue(level.sets.contains("a", FAR));
        level.nothingLeft();
        level.sets.untrack("a", FAR);
        assertEquals(List.of("send a@1000", "forget a@1000"), level.log);
    }

    /** One of the two ends: the other keeps the chunk, and its ticket if it is the watch. */
    @Test
    void trackedAndWatchedAtOnce() {
        level.sets.track("a", FAR);
        level.sets.watch("a", FAR);
        level.sets.untrack("a", FAR);
        assertEquals(Set.of("a@1000"), level.tickets);
        assertTrue(level.sets.contains("a", FAR));
        level.sets.track("a", FAR);
        level.sets.unwatch("a", FAR);
        level.nothingLeft();
        assertTrue(level.sets.contains("a", FAR));
        assertFalse(level.log.contains("forget a@1000"));
        level.sets.watch("a", FAR);
        level.sets.leave("a");
        level.nothingLeft();
        assertEquals(1, level.log.stream().filter("forget a@1000"::equals).count());
    }
}

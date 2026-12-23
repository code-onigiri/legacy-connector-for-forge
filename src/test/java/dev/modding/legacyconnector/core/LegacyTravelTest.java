package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** The travel of the shims: the teleporter places the traveller once it is there, and not at all when the move was refused. */
class LegacyTravelTest {
    private static final class Being {
        final boolean player;
        String level;
        int x;

        Being(boolean player, String level) {
            this.player = player;
            this.level = level;
        }
    }

    private final Being player = new Being(true, "home");
    private final List<Integer> sent = new ArrayList<>();
    private boolean refuse;
    private int moves;

    /** As the game: a player moves itself and a refusal is not told, another entity is copied and a refusal is null. */
    private Being move(Being e, String to) {
        if (refuse) return e.player ? e : null;
        if (e.level.equals(to)) return e;
        moves++;
        Being there = e.player ? e : new Being(false, to);
        e.level = e.player ? to : "removed";
        return there;
    }

    private Being go(Being e, String to, Consumer<Being> teleporter) {
        return LegacyTravel.go(to, b -> b.level, () -> move(e, to), teleporter, b -> sent.add(b.x));
    }

    @Test
    void theTeleporterDecidesWhereThePlayerEnds() {
        assertSame(player, go(player, "nether", b -> b.x = 7));
        assertEquals("nether", player.level);
        assertEquals(List.of(7), sent);
        assertEquals(1, moves);
    }

    @Test
    void withoutATeleporter() {
        assertSame(player, go(player, "nether", null));
        assertEquals(List.of(), sent);
    }

    @Test
    void aRefusedMoveIsNotPlaced() {
        refuse = true;
        for (Being e : List.of(player, new Being(false, "home"))) {
            assertNull(go(e, "nether", b -> b.x = 7));
            assertEquals("home", e.level);
            assertEquals(0, e.x);
        }
        assertEquals(List.of(), sent);
        assertEquals(0, moves);
    }

    @Test
    void theCopyOfAnotherEntityIsPlaced() {
        Being pig = new Being(false, "home");
        Being there = go(pig, "nether", b -> b.x = 7);
        assertNotSame(pig, there);
        assertEquals(0, pig.x);
        assertEquals(7, there.x);
        assertEquals("removed", pig.level);
        assertEquals(1, moves);
    }

    @Test
    void withinOneLevel() {
        go(player, "home", b -> b.x = 7);
        assertEquals(7, player.x);
        assertEquals(0, moves);
    }

    @Test
    void aTeleporterThatSendsThePlayerOn() {
        go(player, "nether", b -> go(b, "end", c -> c.x = 9));
        assertEquals("end", player.level);
        assertEquals(List.of(9, 9), sent);
        assertEquals(2, moves);
    }

    @Test
    void aTeleporterThatThrows() {
        assertThrows(IllegalStateException.class, () -> go(player, "nether", b -> {
            b.x = 3;
            throw new IllegalStateException();
        }));
        assertEquals("nether", player.level);
        assertEquals(List.of(3), sent);
    }
}

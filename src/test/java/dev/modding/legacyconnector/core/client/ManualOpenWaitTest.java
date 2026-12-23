package dev.modding.legacyconnector.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** #504: a manually opened container whose window id arrives before the mod's screen (IC2 builds it a client tick later). */
class ManualOpenWaitTest {
    /** A game whose screen appears after a given number of ticks. */
    private static final class FakeGame implements ManualOpenWait.Host {
        int screenAfter = Integer.MAX_VALUE;
        int tick;
        Integer adopted;
        final List<String> sent = new ArrayList<>();

        @Override
        public boolean adopt(int windowId) {
            if (tick < screenAfter) return false;
            adopted = windowId;
            return true;
        }

        @Override
        public void resync(int windowId) {
            sent.add("resync " + windowId);
        }

        @Override
        public void close(int windowId) {
            sent.add("close " + windowId);
        }
    }

    private static void ticks(ManualOpenWait wait, FakeGame game, int n) {
        for (int i = 0; i < n; i++) {
            game.tick++;
            wait.tick(game);
        }
    }

    @Test
    void screenAlreadyOpenTakesTheIdWithoutResync() {
        var wait = new ManualOpenWait();
        var game = new FakeGame();
        game.screenAfter = 0;
        wait.opened(7, game);
        ticks(wait, game, 5);
        assertEquals(7, game.adopted);
        assertEquals(List.of(), game.sent);
        assertEquals(-1, wait.pending());
    }

    @Test
    void payloadFirstScreenNextTickIsAdoptedAndResynced() {
        var wait = new ManualOpenWait();
        var game = new FakeGame();
        game.screenAfter = 1;
        wait.opened(3, game);
        assertEquals(3, wait.pending());
        ticks(wait, game, 1);
        assertEquals(3, game.adopted);
        assertEquals(List.of("resync 3"), game.sent);
        ticks(wait, game, ManualOpenWait.WAIT_TICKS);
        assertEquals(List.of("resync 3"), game.sent);
    }

    @Test
    void screenOnTheLastTickStillCounts() {
        var wait = new ManualOpenWait();
        var game = new FakeGame();
        game.screenAfter = ManualOpenWait.WAIT_TICKS;
        wait.opened(4, game);
        ticks(wait, game, ManualOpenWait.WAIT_TICKS + 5);
        assertEquals(4, game.adopted);
        assertEquals(List.of("resync 4"), game.sent);
    }

    @Test
    void noScreenInTimeClosesOnce() {
        var wait = new ManualOpenWait();
        var game = new FakeGame();
        wait.opened(9, game);
        ticks(wait, game, ManualOpenWait.WAIT_TICKS - 1);
        assertEquals(List.of(), game.sent);
        ticks(wait, game, 1);
        assertEquals(List.of("close 9"), game.sent);
        game.screenAfter = 0;
        ticks(wait, game, 10);
        assertEquals(List.of("close 9"), game.sent);
        assertEquals(null, game.adopted);
    }

    @Test
    void aNewerOpenReplacesTheWaitingOne() {
        var wait = new ManualOpenWait();
        var game = new FakeGame();
        wait.opened(1, game);
        ticks(wait, game, 3);
        wait.opened(2, game);
        game.screenAfter = game.tick + 2;
        ticks(wait, game, 5);
        assertEquals(2, game.adopted);
        assertEquals(List.of("resync 2"), game.sent);
    }
}

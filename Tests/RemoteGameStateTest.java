package Tests;

import networking.RemoteGameState;
import org.junit.jupiter.api.Test;
import protocol.common.ErrorCode;
import protocol.common.position.HandPosition;
import protocol.common.position.NumberedPilePosition;
import protocol.common.position.StockPilePosition;
import protocol.server.Play;
import protocol.server.Queue;
import protocol.server.Round;
import protocol.server.Start;
import protocol.server.Stock;
import protocol.server.Table;
import protocol.server.Turn;
import protocol.server.Winner;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RemoteGameStateTest {

    private RemoteGameState readyState() {
        RemoteGameState state = new RemoteGameState("Alice");
        state.applyMessage(new Start(new String[]{"Alice", "Bob"}).transformToProtocolString());
        state.applyMessage(new protocol.server.Hand(new String[]{"1", "2", "3", "4", "5"}).transformToProtocolString());
        state.applyMessage(new Stock("Alice", "5").transformToProtocolString());
        state.applyMessage(new Stock("Bob", "SB").transformToProtocolString());
        state.applyMessage(new Turn("Alice").transformToProtocolString());
        return state;
    }

    @Test
    void startRequiresInitialSyncBeforeRender() {
        RemoteGameState state = new RemoteGameState("Alice");
        RemoteGameState.Update start =
                state.applyMessage(new Start(new String[]{"Alice", "Bob"}).transformToProtocolString());
        assertFalse(start.shouldRender);
        assertEquals("Game started.", start.notice);
        assertTrue(state.isStarted());
        assertEquals(List.of("Alice", "Bob"), state.getPlayers());

        assertFalse(state.applyMessage(
                new protocol.server.Hand(new String[]{"1", "2", "3", "4", "5"}).transformToProtocolString()
        ).shouldRender);
        assertFalse(state.applyMessage(new Stock("Alice", "5").transformToProtocolString()).shouldRender);
        assertFalse(state.applyMessage(new Stock("Bob", "SB").transformToProtocolString()).shouldRender);
        RemoteGameState.Update turn = state.applyMessage(new Turn("Alice").transformToProtocolString());
        assertTrue(turn.shouldRender);
        assertEquals("Your turn.", state.getLastEvent());

        RemoteGameState.PlayerView alice = state.getPlayerView("Alice");
        RemoteGameState.PlayerView bob = state.getPlayerView("Bob");
        assertEquals(30, alice.stockCount);
        assertEquals(30, bob.stockCount);
        assertEquals("5", alice.stockTop);
        assertEquals("SB", bob.stockTop);
        assertEquals(List.of("1", "2", "3", "4", "5"), state.getHand());
    }

    @Test
    void queueSetsQueuedAndNotice() {
        RemoteGameState state = new RemoteGameState("Alice");
        RemoteGameState.Update update = state.applyMessage(new Queue().transformToProtocolString());
        assertFalse(update.shouldRender);
        assertEquals("Waiting for more players.", update.notice);
        assertTrue(state.isQueued());
        assertEquals("Waiting for more players.", state.getLastEvent());
    }

    @Test
    void playFromStockUpdatesBuildPileAndStockCount() {
        RemoteGameState state = readyState();
        RemoteGameState.Update update = state.applyMessage(playMessage(
                "Alice",
                new StockPilePosition(),
                new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)
        ));
        assertTrue(update.shouldRender);

        RemoteGameState.BuildPileView[] buildPiles = state.getBuildPiles();
        assertEquals(1, buildPiles[0].size);
        assertEquals("5", buildPiles[0].topToken);

        RemoteGameState.PlayerView alice = state.getPlayerView("Alice");
        assertEquals(29, alice.stockCount);
        assertNull(alice.stockTop);
    }

    @Test
    void playFromHandUpdatesDiscardTop() {
        RemoteGameState state = readyState();
        state.applyMessage(playMessage(
                "Alice",
                new HandPosition(new protocol.common.Card((Integer) null)),
                new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, 2)
        ));

        RemoteGameState.PlayerView alice = state.getPlayerView("Alice");
        assertEquals("SB", alice.discardTops[2]);
    }

    @Test
    void tableMessageUpdatesBuildPilesAndDiscards() {
        RemoteGameState state = readyState();
        Table.PlayerTable[] players = {
                new Table.PlayerTable("Alice.9", null, "1", "2", "3", "4"),
                new Table.PlayerTable("Bob.X", null, null, null, null, null)
        };
        Table table = new Table(players, "1", null, "SB3", "4");
        state.applyMessage(table.transformToProtocolString());

        RemoteGameState.BuildPileView[] buildPiles = state.getBuildPiles();
        assertEquals(1, buildPiles[0].size);
        assertEquals("1", buildPiles[0].topToken);
        assertEquals(0, buildPiles[1].size);
        assertNull(buildPiles[1].topToken);
        assertEquals(3, buildPiles[2].size);
        assertEquals("SB3", buildPiles[2].topToken);
        assertEquals(4, buildPiles[3].size);
        assertEquals("4", buildPiles[3].topToken);

        RemoteGameState.PlayerView alice = state.getPlayerView("Alice");
        RemoteGameState.PlayerView bob = state.getPlayerView("Bob");
        assertEquals("9", alice.stockTop);
        assertEquals("1", alice.discardTops[0]);
        assertEquals("2", alice.discardTops[1]);
        assertEquals("3", alice.discardTops[2]);
        assertEquals("4", alice.discardTops[3]);
        assertNull(bob.stockTop);
        assertNull(bob.discardTops[0]);
    }

    @Test
    void scoresAndErrorsAreTracked() {
        RemoteGameState state = readyState();
        Round.Score[] scores = {
                new Round.Score("Alice", 25),
                new Round.Score("Bob", 10)
        };
        RemoteGameState.Update round = state.applyMessage(new Round(scores).transformToProtocolString());
        assertTrue(round.shouldRender);
        assertEquals("Round finished.", round.notice);

        RemoteGameState.PlayerView alice = state.getPlayerView("Alice");
        RemoteGameState.PlayerView bob = state.getPlayerView("Bob");
        assertEquals(25, alice.score);
        assertEquals(10, bob.score);

        Winner.Score[] winners = {
                new Winner.Score("Alice", 500),
                new Winner.Score("Bob", 320)
        };
        RemoteGameState.Update winner = state.applyMessage(new Winner(winners).transformToProtocolString());
        assertTrue(winner.shouldRender);
        assertEquals("Game finished. Winner: Alice (500)", winner.notice);
        assertEquals("Game finished. Winner: Alice (500)", state.getLastEvent());

        RemoteGameState.Update error = state.applyMessage(
                new protocol.server.Error(ErrorCode.COMMAND_NOT_ALLOWED).transformToProtocolString()
        );
        assertFalse(error.shouldRender);
        assertEquals("Server error 205", error.notice);
        assertEquals("Server error 205", state.getLastEvent());
    }

    private String playMessage(String player,
                               protocol.common.position.Position from,
                               protocol.common.position.Position to) {
        return new Play(
                new TokenPosition(from.toString()),
                new TokenPosition(to.toString()),
                player
        ).transformToProtocolString();
    }

    private static final class TokenPosition implements javax.swing.text.Position {
        private final String token;

        private TokenPosition(String token) {
            this.token = token;
        }

        @Override
        public int getOffset() {
            return 0;
        }

        @Override
        public String toString() {
            return token;
        }
    }
}

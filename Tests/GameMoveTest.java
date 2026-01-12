package Tests;

import Model.Board;
import Model.Card;
import Model.Game;
import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.Player;
import Model.piles.DiscardPile;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameMoveTest {

    private static class TestPlayer extends Player {
        TestPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Board board) {
            return null;
        }
    }

    @Test
    void stockMovePlacesCardOnBuildPile() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        p1.getStockPile().draw(new Card(1, Card.CardColor.BLUE));

        Game.MoveResult result = game.applyMove(new StockMoves('s', 0), p1);

        assertTrue(result.isApplied());
        assertFalse(result.isEndTurn());
        assertEquals(0, p1.getStockPile().size());
        assertEquals(1, game.getBuildPile(0).size());
        assertEquals(1, game.getBuildPile(0).peekTopCard().getCardNumber());
    }

    @Test
    void stockMoveIsIllegalWhenStockEmpty() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        Game.MoveResult result = game.applyMove(new StockMoves('s', 0), p1);

        assertFalse(result.isApplied());
        assertFalse(result.isEndTurn());
        assertTrue(result.getMessage().contains("Stock pile is empty"));
    }

    @Test
    void handToDiscardEndsTurn() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        p1.getHand().draw(new Card(7, Card.CardColor.RED));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'd', 1), p1);

        assertTrue(result.isApplied());
        assertTrue(result.isEndTurn());
        assertEquals(0, p1.getHand().size());
        assertEquals(1, p1.getDiscardPile(1).size());
    }

    @Test
    void handToBuildPlacesCard() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        p1.getHand().draw(new Card(1, Card.CardColor.GREEN));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'b', 0), p1);

        assertTrue(result.isApplied());
        assertFalse(result.isEndTurn());
        assertEquals(0, p1.getHand().size());
        assertEquals(1, game.getBuildPile(0).size());
    }

    @Test
    void discardToBuildPlacesCard() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        DiscardPile discard = p1.getDiscardPile(1);
        discard.discard(new Card(1, Card.CardColor.YELLOW));

        Game.MoveResult result = game.applyMove(new CardMoves('d', 1, 'b', 0), p1);

        assertTrue(result.isApplied());
        assertFalse(result.isEndTurn());
        assertEquals(0, discard.size());
        assertEquals(1, game.getBuildPile(0).size());
    }

    @Test
    void discardMoveIsIllegalWhenDiscardEmpty() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        Game.MoveResult result = game.applyMove(new CardMoves('d', 1, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Discard pile 1 is empty"));
    }

    @Test
    void invalidBuildIndexReturnsIllegal() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        p1.getStockPile().draw(new Card(1, Card.CardColor.BLUE));

        Game.MoveResult result = game.applyMove(new StockMoves('s', Board.BUILD_PILE_COUNT), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Build pile index out of range"));
    }

    @Test
    void invalidHandIndexReturnsIllegal() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        p1.getHand().draw(new Card(1, Card.CardColor.BLUE));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 2, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Hand index out of range"));
    }

    @Test
    void unknownMoveReturnsIllegal() {
        TestPlayer p1 = new TestPlayer("P1");
        TestPlayer p2 = new TestPlayer("P2");
        Game game = createGame(p1, p2);

        Moves unknown = new Moves() {
            @Override
            public boolean endTurn() {
                return false;
            }
        };

        Game.MoveResult result = game.applyMove(unknown, p1);

        assertFalse(result.isApplied());
        assertEquals("Unknown move.", result.getMessage());
    }

    private Game createGame(TestPlayer p1, TestPlayer p2) {
        Game game = new Game(List.of(p1, p2));
        game.startNewRound(p1);
        clearPlayer(p1);
        clearPlayer(p2);
        return game;
    }

    private void clearPlayer(Player player) {
        player.getHand().clear();
        player.getStockPile().clear();
        for (int i = 1; i <= player.SIZE; i++) {
            player.getDiscardPile(i).clear();
        }
    }
}

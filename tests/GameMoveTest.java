package tests;

import local.model.Board;
import local.model.Card;
import local.model.Game;
import local.model.moves.CardMoves;
import local.model.moves.Moves;
import local.model.moves.StockMoves;
import local.model.players.Player;
import local.model.piles.DiscardPile;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameMoveTest {
    private TestPlayer p1;
    private TestPlayer p2;
    private Game game;

    private static class TestPlayer extends Player {
        TestPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    @BeforeEach
    void setUp() {
        p1 = new TestPlayer("P1");
        p2 = new TestPlayer("P2");
        game = new Game(List.of(p1, p2));
        game.startNewRound(p1);
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);
    }

    @Test
    void stockMovePlacesCardOnBuildPile() {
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
        Game.MoveResult result = game.applyMove(new StockMoves('s', 0), p1);

        assertFalse(result.isApplied());
        assertFalse(result.isEndTurn());
        assertTrue(result.getMessage().contains("Stock pile is empty"));
    }

    @Test
    void handToDiscardEndsTurn() {
        p1.getHand().draw(new Card(7, Card.CardColor.RED));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'd', 1), p1);

        assertTrue(result.isApplied());
        assertTrue(result.isEndTurn());
        assertEquals(0, p1.getHand().size());
        assertEquals(1, p1.getDiscardPile(1).size());
    }

    @Test
    void handToBuildPlacesCard() {
        p1.getHand().draw(new Card(1, Card.CardColor.GREEN));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'b', 0), p1);

        assertTrue(result.isApplied());
        assertFalse(result.isEndTurn());
        assertEquals(0, p1.getHand().size());
        assertEquals(1, game.getBuildPile(0).size());
    }

    @Test
    void discardToBuildPlacesCard() {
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
        Game.MoveResult result = game.applyMove(new CardMoves('d', 1, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Discard pile 1 is empty"));
    }

    @Test
    void invalidBuildIndexReturnsIllegal() {
        p1.getStockPile().draw(new Card(1, Card.CardColor.BLUE));

        Game.MoveResult result = game.applyMove(new StockMoves('s', Board.BUILD_PILE_COUNT), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Build pile index out of range"));
    }

    @Test
    void invalidHandIndexReturnsIllegal() {
        p1.getHand().draw(new Card(1, Card.CardColor.BLUE));

        Game.MoveResult result = game.applyMove(new CardMoves('h', 2, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Hand index out of range"));
    }

    @Test
    void unknownMoveReturnsIllegal() {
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

}

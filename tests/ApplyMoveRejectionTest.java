package tests;

import local.model.Card;
import local.model.Game;
import local.model.moves.CardMoves;
import local.model.moves.StockMoves;
import local.model.players.ComputerPlayer;
import local.model.players.NaiveStrategy;
import local.model.players.Player;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApplyMoveRejectionTest {
    private Player newPlayer(String name) {
        return new ComputerPlayer(name, new Hand(), new StockPile(), new NaiveStrategy());
    }

    @Test
    void rejectedDiscardMoveDoesNotRemoveCard() {
        Player p1 = newPlayer("P1");
        Player p2 = newPlayer("P2");
        Game game = new Game(List.of(p1, p2));
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);

        Card discardCard = new Card(5, Card.CardColor.RED);
        p1.getDiscardPile(1).discard(discardCard);

        int sizeBefore = p1.getDiscardPile(1).size();
        Card topBefore = p1.getDiscardPile(1).peekTopCard();

        Game.MoveResult result = game.applyMove(new CardMoves('d', 1, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertEquals(sizeBefore, p1.getDiscardPile(1).size());
        assertSame(topBefore, p1.getDiscardPile(1).peekTopCard());
        assertEquals(0, game.getBuildPile(0).size());
    }

    @Test
    void rejectedStockMoveDoesNotConsumeCard() {
        Player p1 = newPlayer("P1");
        Player p2 = newPlayer("P2");
        Game game = new Game(List.of(p1, p2));
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);

        Card stockCard = new Card(2, Card.CardColor.RED); // build piles expect 1
        p1.getStockPile().draw(stockCard);

        Game.MoveResult result = game.applyMove(new StockMoves('s', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Cannot place stock card"));
        assertEquals(1, p1.getStockPile().size());
        assertSame(stockCard, p1.getStockPile().peekTopCard());
        assertEquals(0, game.getBuildPile(0).size());
    }

    @Test
    void rejectedHandToBuildDoesNotConsumeCard() {
        Player p1 = newPlayer("P1");
        Player p2 = newPlayer("P2");
        Game game = new Game(List.of(p1, p2));
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);

        Card handCard = new Card(2, Card.CardColor.YELLOW);
        p1.getHand().draw(handCard);

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'b', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Cannot place that card"));
        assertEquals(1, p1.getHand().size());
        assertSame(handCard, p1.getHand().getCard(1));
        assertEquals(0, game.getBuildPile(0).size());
    }

    @Test
    void unknownTargetFromHandIsRejectedWithoutRemovingCard() {
        Player p1 = newPlayer("P1");
        Player p2 = newPlayer("P2");
        Game game = new Game(List.of(p1, p2));
        TestSupport.clearPlayer(p1);
        TestSupport.clearPlayer(p2);

        Card handCard = new Card(1, Card.CardColor.GREEN);
        p1.getHand().draw(handCard);

        Game.MoveResult result = game.applyMove(new CardMoves('h', 1, 'x', 0), p1);

        assertFalse(result.isApplied());
        assertTrue(result.getMessage().contains("Unknown target pile"));
        assertEquals(1, p1.getHand().size());
        assertSame(handCard, p1.getHand().getCard(1));
    }

    @Test
    void nullMoveEndsTurn() {
        Player p1 = newPlayer("P1");
        Player p2 = newPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        Game.MoveResult result = game.applyMove(null, p1);

        assertFalse(result.isApplied());
        assertTrue(result.isEndTurn());
        assertEquals("Turn ended.", result.getMessage());
    }
}

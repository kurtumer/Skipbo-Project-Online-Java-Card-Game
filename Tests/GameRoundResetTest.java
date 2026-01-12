package Tests;

import Model.Board;
import Model.Card;
import Model.Game;
import Model.Moves.Moves;
import Model.Players.Player;
import Model.piles.DiscardPile;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GameRoundResetTest {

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
    void startNewRoundResetsPilesAndDealsCards() {
        Player p1 = new TestPlayer("P1");
        Player p2 = new TestPlayer("P2");
        Game game = new Game(List.of(p1, p2));

        p1.getHand().draw(new Card(1, Card.CardColor.GREEN));
        p1.getDiscardPile(1).discard(new Card(2, Card.CardColor.BLUE));
        p2.getDiscardPile(2).discard(new Card(3, Card.CardColor.RED));

        game.startNewRound(p2);

        assertSame(p2, game.getCurrentPlayer());
        assertEquals(0, game.getBoard().getCompletedPileSize());

        assertEquals(5, p1.getHand().size());
        assertEquals(5, p2.getHand().size());
        assertEquals(30, p1.getStockPile().size());
        assertEquals(30, p2.getStockPile().size());

        for (int i = 1; i <= p1.SIZE; i++) {
            DiscardPile pile = p1.getDiscardPile(i);
            assertTrue(pile.isEmpty());
        }
        for (int i = 1; i <= p2.SIZE; i++) {
            DiscardPile pile = p2.getDiscardPile(i);
            assertTrue(pile.isEmpty());
        }
    }
}

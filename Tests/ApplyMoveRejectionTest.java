package Tests;

import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Moves.CardMoves;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.Player;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

public class ApplyMoveRejectionTest {

    @Test
    void rejectedDiscardMoveDoesNotRemoveCard() {
        Player p1 = new ComputerPlayer("P1", new Hand(), new StockPile(), new NaiveStrategy());
        Player p2 = new ComputerPlayer("P2", new Hand(), new StockPile(), new NaiveStrategy());
        Game game = new Game(List.of(p1, p2));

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
}

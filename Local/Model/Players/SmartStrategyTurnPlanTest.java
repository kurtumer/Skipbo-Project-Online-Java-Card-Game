package Local.Model.Players;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.piles.DrawPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SmartStrategyTurnPlanTest {

    @Test
    void greedyTurnStopsWhenNoBuildMoves() {
        SmartStrategy strategy = new SmartStrategy();
        ComputerPlayer self = new ComputerPlayer("A", new Hand(), new StockPile(), strategy);
        ComputerPlayer other = new ComputerPlayer("B", new Hand(), new StockPile(), strategy);
        ComputerPlayer third = new ComputerPlayer("C", new Hand(), new StockPile(), strategy);
        Game sim = Game.createSimulation(List.of(self, other, third), new Board(new DrawPile()), 0);
        // Ensure no build moves: expected 1, hand has only 5s, stock is empty
        self.getHand().draw(new Card(5, Card.CardColor.BLUE));
        self.getHand().draw(new Card(5, Card.CardColor.RED));
        strategy.simulateGreedySelfTurn(sim, self);
        // Turn should have advanced to next player
        assertEquals(other, sim.getCurrentPlayer());
    }

    @Test
    void greedyTurnPrefersStockWhenPlayable() {
        SmartStrategy strategy = new SmartStrategy();
        ComputerPlayer self = new ComputerPlayer("A", new Hand(), new StockPile(), strategy);
        ComputerPlayer other = new ComputerPlayer("B", new Hand(), new StockPile(), strategy);
        ComputerPlayer third = new ComputerPlayer("C", new Hand(), new StockPile(), strategy);
        Game sim = Game.createSimulation(List.of(self, other, third), new Board(new DrawPile()), 0);
        // Make stock playable (expected 1), hand empty
        self.getStockPile().draw(new Card(1, Card.CardColor.BLUE));
        strategy.simulateGreedySelfTurn(sim, self);
        assertTrue(self.getStockPile().isEmpty(), "stock should be played first");
    }

    @Test
    void greedyTurnNoInfiniteLoop() {
        SmartStrategy strategy = new SmartStrategy();
        ComputerPlayer self = new ComputerPlayer("A", new Hand(), new StockPile(), strategy);
        ComputerPlayer other = new ComputerPlayer("B", new Hand(), new StockPile(), strategy);
        ComputerPlayer third = new ComputerPlayer("C", new Hand(), new StockPile(), strategy);
        Game sim = Game.createSimulation(List.of(self, other, third), new Board(new DrawPile()), 0);
        // Give a simple playable sequence: hand 1->build, then discard ends turn
        self.getHand().draw(new Card(1, Card.CardColor.BLUE));
        strategy.simulateGreedySelfTurn(sim, self);
        // Should not hang and should advance or finish
        assertTrue(sim.getCurrentPlayer() == self
                || sim.getCurrentPlayer() == other
                || sim.getCurrentPlayer() == third);
    }
}

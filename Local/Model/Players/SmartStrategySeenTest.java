package Local.Model.Players;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.SmartStrategy;
import Local.Model.piles.DrawPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SmartStrategySeenTest {

    @Test
    void countsDuplicatesByValue() {
        SmartStrategy strategy = new SmartStrategy();
        ComputerPlayer self = new ComputerPlayer("A", new Hand(), new StockPile(), strategy);
        ComputerPlayer other = new ComputerPlayer("B", new Hand(), new StockPile(), new NaiveStrategy());
        ComputerPlayer third = new ComputerPlayer("C", new Hand(), new StockPile(), new NaiveStrategy());

        // Construct a minimal simulation board with no hidden information filled.
        Game game = Game.createSimulation(List.of(self, other, third), new Board(new DrawPile()), 0);

        // Two different Card instances with the same number must both be counted.
        self.getHand().draw(new Card(3, Card.CardColor.BLUE));
        self.getHand().draw(new Card(3, Card.CardColor.RED));
        self.getDiscardPile(1).discard(new Card(5, Card.CardColor.GREEN));
        other.getDiscardPile(1).discard(new Card(5, Card.CardColor.BLUE));

        SmartStrategy.VisibleTally tally = strategy.tallyVisible(game, self);

        assertEquals(2, tally.numbers[3], "duplicate 3s should both be counted");
        assertEquals(2, tally.numbers[5], "both visible 5s should be counted");
        assertEquals(4, tally.total, "total visible cards should include duplicates");
    }

    @Test
    void ucbStillExploresAndPrefersBetterArm() {
        SmartStrategy strategy = new SmartStrategy();
        DoubleAdder[] totals = {new DoubleAdder(), new DoubleAdder()};
        LongAdder[] visits = {new LongAdder(), new LongAdder()};
        Random rng = new Random(1234L);

        // Arm 0 is better (0.8 reward) but arm 1 must still be explored.
        for (int i = 0; i < 400; i++) {
            int choice = strategy.selectCandidateIndex(totals, visits, rng);
            if (choice == 0) {
                totals[0].add(0.8);
            } else {
                totals[1].add(0.2);
            }
            visits[choice].increment();
        }

        assertTrue(visits[0].sum() > visits[1].sum(), "better arm should be chosen more often");
        assertTrue(visits[1].sum() > 0, "exploration should visit the worse arm at least once");
    }
}

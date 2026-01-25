package tests;

import local.model.Game;
import local.model.moves.Move;
import local.model.players.ComputerPlayer;
import local.model.players.Player;
import local.model.players.Strategy;

import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ComputerPlayerTest {
    private Hand hand;
    private StockPile stockPile;

    @BeforeEach
    void setUp() {
        hand = new Hand();
        stockPile = new StockPile();
    }

    private static class DummyMove implements Move {
        @Override
        public boolean endTurn() {
            return false;
        }
    }

    private static class RecordingStrategy implements Strategy {
        Game lastGame;
        Player lastPlayer;
        Move toReturn;

        RecordingStrategy(Move toReturn) {
            this.toReturn = toReturn;
        }

        @Override
        public String getName() {
            return "RecordingStrategy";
        }

        @Override
        public Move determineMove(Game game, Player player) {
            this.lastGame = game;
            this.lastPlayer = player;
            return toReturn;
        }
    }

    @Test
    void determineMoveShouldDelegateToStrategyAndReturnItsResult() {
        Move expectedMove = new DummyMove();
        RecordingStrategy strategy = new RecordingStrategy(expectedMove);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        Game game = null;

        Move actualMove = cpu.determineMove(game);

        assertSame(expectedMove, actualMove);

        assertSame(game, strategy.lastGame);
        assertSame(cpu, strategy.lastPlayer);
    }

    @Test
    void getStrategyShouldReturnCurrentStrategy() {
        Strategy strategy = new RecordingStrategy(new DummyMove());

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        assertSame(strategy, cpu.getStrategy());
    }

    @Test
    void setStrategyShouldReplaceStrategyUsedByDetermineMove() {
        RecordingStrategy strategy1 = new RecordingStrategy(new DummyMove());
        Move expectedMove2 = new DummyMove();
        RecordingStrategy strategy2 = new RecordingStrategy(expectedMove2);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy1);

        cpu.setStrategy(strategy2);

        Move actualMove = cpu.determineMove(null);

        assertSame(expectedMove2, actualMove);
        assertSame(cpu, strategy2.lastPlayer);

        assertNull(strategy1.lastPlayer);
        assertNull(strategy1.lastGame);
    }
}

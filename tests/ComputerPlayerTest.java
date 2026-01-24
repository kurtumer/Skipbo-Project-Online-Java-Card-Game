package tests;

import local.model.Game;
import local.model.moves.Moves;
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

    private static class DummyMoves implements Moves {
        @Override
        public boolean endTurn() {
            return false;
        }
    }

    private static class RecordingStrategy implements Strategy {
        Game lastGame;
        Player lastPlayer;
        Moves toReturn;

        RecordingStrategy(Moves toReturn) {
            this.toReturn = toReturn;
        }

        @Override
        public String getName() {
            return "RecordingStrategy";
        }

        @Override
        public Moves determineMove(Game game, Player player) {
            this.lastGame = game;
            this.lastPlayer = player;
            return toReturn;
        }
    }

    @Test
    void determineMoveShouldDelegateToStrategyAndReturnItsResult() {
        Moves expectedMoves = new DummyMoves();
        RecordingStrategy strategy = new RecordingStrategy(expectedMoves);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        Game game = null;

        Moves actualMoves = cpu.determineMove(game);

        assertSame(expectedMoves, actualMoves);

        assertSame(game, strategy.lastGame);
        assertSame(cpu, strategy.lastPlayer);
    }

    @Test
    void getStrategyShouldReturnCurrentStrategy() {
        Strategy strategy = new RecordingStrategy(new DummyMoves());

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        assertSame(strategy, cpu.getStrategy());
    }

    @Test
    void setStrategyShouldReplaceStrategyUsedByDetermineMove() {
        RecordingStrategy strategy1 = new RecordingStrategy(new DummyMoves());
        Moves expectedMoves2 = new DummyMoves();
        RecordingStrategy strategy2 = new RecordingStrategy(expectedMoves2);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy1);

        cpu.setStrategy(strategy2);

        Moves actualMoves = cpu.determineMove(null);

        assertSame(expectedMoves2, actualMoves);
        assertSame(cpu, strategy2.lastPlayer);

        assertNull(strategy1.lastPlayer);
        assertNull(strategy1.lastGame);
    }
}

package Tests;

import Model.Board;
import Model.Moves.Moves;
import Model.Players.ComputerPlayer;
import Model.Players.Player;
import Model.Players.Strategy;

import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ComputerPlayerTest {

    private static class DummyMoves implements Moves {
        @Override
        public boolean endTurn() {
            return false;
        }
    }

    private static class RecordingStrategy implements Strategy {
        Board lastBoard;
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
        public Moves determineMove(Board board, Player player) {
            this.lastBoard = board;
            this.lastPlayer = player;
            return toReturn;
        }
    }

    @Test
    void determineMoveShouldDelegateToStrategyAndReturnItsResult() {

        Hand hand = new Hand();
        StockPile stockPile = new StockPile();
        Moves expectedMoves = new DummyMoves();
        RecordingStrategy strategy = new RecordingStrategy(expectedMoves);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        Board board = null;

        Moves actualMoves = cpu.determineMove(board);

        assertSame(expectedMoves, actualMoves);

        assertSame(board, strategy.lastBoard);
        assertSame(cpu, strategy.lastPlayer);
    }

    @Test
    void getStrategyShouldReturnCurrentStrategy() {
        Hand hand = new Hand();
        StockPile stockPile = new StockPile();
        Strategy strategy = new RecordingStrategy(new DummyMoves());

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy);

        assertSame(strategy, cpu.getStrategy());
    }

    @Test
    void setStrategyShouldReplaceStrategyUsedByDetermineMove() {

        Hand hand = new Hand();
        StockPile stockPile = new StockPile();

        RecordingStrategy strategy1 = new RecordingStrategy(new DummyMoves());
        Moves expectedMoves2 = new DummyMoves();
        RecordingStrategy strategy2 = new RecordingStrategy(expectedMoves2);

        ComputerPlayer cpu = new ComputerPlayer("CPU", hand, stockPile, strategy1);

        cpu.setStrategy(strategy2);

        Moves actualMoves = cpu.determineMove(null);

        assertSame(expectedMoves2, actualMoves);
        assertSame(cpu, strategy2.lastPlayer);

        assertNull(strategy1.lastPlayer);
        assertNull(strategy1.lastBoard);
    }
}

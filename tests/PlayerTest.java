package tests;

import local.model.Board;
import local.model.Game;
import local.model.moves.Moves;
import local.model.players.Player;
import local.model.piles.DiscardPile;
import local.model.piles.Hand;
import local.model.piles.StockPile;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerTest {
    private Hand hand;
    private StockPile stock;

    @BeforeEach
    void setUp() {
        hand = new Hand();
        stock = new StockPile();
    }

    private static class DummyMoves implements Moves {
        private final boolean endTurn;

        DummyMoves(boolean endTurn) {
            this.endTurn = endTurn;
        }

        @Override
        public boolean endTurn() {
            return endTurn;
        }
    }

    private static class TestPlayer extends Player {
        private final List<Moves> scriptedMoves;
        private int idx = 0;

        TestPlayer(String name, Hand hand, StockPile stockPile, List<Moves> scriptedMoves) {
            super(name, hand, stockPile);
            this.scriptedMoves = scriptedMoves;
        }

        @Override
        public Moves determineMove(Game game) {
            if (idx >= scriptedMoves.size()) {
                return new DummyMoves(true);
            }
            return scriptedMoves.get(idx++);
        }
    }


    private static class FakeGame extends Game {
        private final Board board;
        int applyMoveCallCount = 0;
        int refillHandCallCount = 0;
        final List<Moves> appliedMoves = new ArrayList<>();
        final List<Player> appliedPlayers = new ArrayList<>();


        FakeGame(Board board) {
            super(buildPlayers());
            this.board = board;
        }

        private static List<Player> buildPlayers() {
            Player p1 = new TestPlayer("Dummy", new Hand(), new StockPile(), List.of(new DummyMoves(true)));
            Player p2 = new TestPlayer("Dummy2", new Hand(), new StockPile(), List.of(new DummyMoves(true)));
            return List.of(p1, p2);
        }

        @Override
        public Board getBoard() {
            return board;
        }

        @Override
        public MoveResult applyMove(Moves move, Player player) {
            applyMoveCallCount++;
            appliedMoves.add(move);
            appliedPlayers.add(player);
            if (move == null) {
                return MoveResult.endTurn("Turn ended.");
            }
            return MoveResult.applied(move.endTurn());
        }

        @Override
        public void refillHand(Player player) {
            refillHandCallCount++;
        }
    }

    @Test
    void constructorShouldSetNameHandStockPileAndCreateFourDiscardPiles() {
        Player p = new TestPlayer("Alice", hand, stock, List.of(new DummyMoves(true)));

        assertEquals("Alice", p.getName());
        assertSame(hand, p.getHand());
        assertSame(stock, p.getStockPile());

        DiscardPile d1 = p.getDiscardPile(1);
        DiscardPile d2 = p.getDiscardPile(2);
        DiscardPile d3 = p.getDiscardPile(3);
        DiscardPile d4 = p.getDiscardPile(4);

        assertNotNull(d1);
        assertNotNull(d2);
        assertNotNull(d3);
        assertNotNull(d4);

        assertNotSame(d1, d2);
        assertNotSame(d2, d3);
        assertNotSame(d3, d4);

        assertSame(d1, p.getIndexedDiscardPile(1));
        assertSame(d4, p.getIndexedDiscardPile(4));
    }

    @Test
    void stockPileShouldBeConstructorAssigned() {
        Player p = new TestPlayer("Bob", hand, stock, List.of(new DummyMoves(true)));

        assertSame(stock, p.getStockPile());
    }

    @Test
    void makeMoveShouldStopWhenMoveEndsTurn() {
        Board board = null;
        FakeGame game = new FakeGame(board);

        Moves m1 = new DummyMoves(false);
        Moves m2 = new DummyMoves(true); // ends turn
        Player p = new TestPlayer("CPU", hand, stock, List.of(m1, m2));

        p.makeMove(game);

        assertEquals(2, game.applyMoveCallCount);
        assertSame(p, game.appliedPlayers.get(0));
        assertSame(p, game.appliedPlayers.get(1));

        assertSame(m1, game.appliedMoves.get(0));

        assertSame(m2, game.appliedMoves.get(1));
    }

    @Test
    void makeMoveShouldContinueUntilEndTurnEvenIfFirstMovesDoNotEndTurn() {
        Board board = null;
        FakeGame game = new FakeGame(board);

        Moves m1 = new DummyMoves(false);
        Moves m2 = new DummyMoves(false);
        Moves m3 = new DummyMoves(true);
        Player p = new TestPlayer("CPU", hand, stock, List.of(m1, m2, m3));

        p.makeMove(game);

        assertEquals(3, game.applyMoveCallCount);
        assertSame(m1, game.appliedMoves.get(0));
        assertSame(m2, game.appliedMoves.get(1));
        assertSame(m3, game.appliedMoves.get(2));
    }


    @Test
    void makeMoveShouldStopGracefullyWhenDetermineMoveReturnsNull() {
        FakeGame game = new FakeGame(null);

        List<Moves> scripted = new ArrayList<>();
        scripted.add(null);

        Player p = new TestPlayer("CPU", hand, stock, scripted);

        assertDoesNotThrow(() -> p.makeMove(game));

        assertEquals(1, game.applyMoveCallCount);
        assertNull(game.appliedMoves.get(0));

        assertEquals(1, game.refillHandCallCount);
    }

    @Test
    void resetForNewRoundClearsHandStockAndDiscards() {
        Player p = new TestPlayer("Alice", hand, stock, List.of(new DummyMoves(true)));
        hand.draw(new local.model.Card(1, local.model.Card.CardColor.BLUE));
        stock.draw(new local.model.Card(2, local.model.Card.CardColor.RED));
        p.getDiscardPile(1).discard(new local.model.Card(3, local.model.Card.CardColor.GREEN));

        p.resetForNewRound();

        assertTrue(hand.isEmpty());
        assertTrue(stock.isEmpty());
        for (int i = 1; i <= p.SIZE; i++) {
            assertTrue(p.getDiscardPile(i).isEmpty());
        }
    }
}

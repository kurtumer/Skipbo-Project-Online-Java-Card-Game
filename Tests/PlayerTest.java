package Tests;

import Model.Board;
import Model.Card;
import Model.Game;
import Model.Moves.Moves;
import Model.Players.Player;
import Model.piles.DiscardPile;
import Model.piles.Hand;
import Model.piles.StockPile;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Disabled;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerTest {

    private Card card(int n) {
        return new Card(n, Card.CardColor.RED);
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
        public Moves determineMove(Board board) {
            if (idx >= scriptedMoves.size()) {
                return new DummyMoves(true);
            }
            return scriptedMoves.get(idx++);
        }
    }


    private static class FakeGame extends Game {
        private final Board board;
        int applyMovesCallCount = 0;
        int refillHandCallCount = 0;
        final List<Moves> appliedMoves = new ArrayList<>();
        final List<Player> appliedPlayers = new ArrayList<>();


        FakeGame(Board board) {
            super(List.of(
                    new TestPlayer("Dummy1", new Hand(), new StockPile(), List.of(new DummyMoves(true))),
                    new TestPlayer("Dummy2", new Hand(), new StockPile(), List.of(new DummyMoves(true)))
            ));
            this.board = board;
        }

        @Override
        public Board getBoard() {
            return board;
        }

        public MoveResult applyMove(Moves move, Player player) {
            applyMovesCallCount++;
            appliedMoves.add(move);
            appliedPlayers.add(player);

            if (move == null) {
                return moveResult(false, true, "Null move");
            }
            return moveResult(true, move.endTurn(), null);
        }

        @Override
        public void refillHand(Player player) {
            refillHandCallCount++;
        }


        private MoveResult moveResult(boolean applied, boolean endTurn, String message) {
            try {
                Class<?> cls = Game.MoveResult.class;

                for (Constructor<?> c : cls.getDeclaredConstructors()) {
                    Class<?>[] p = c.getParameterTypes();
                    c.setAccessible(true);

                    if (p.length == 2 && p[0] == boolean.class && p[1] == boolean.class) {
                        return (MoveResult) c.newInstance(applied, endTurn);
                    }
                    if (p.length == 3 && p[0] == boolean.class && p[1] == boolean.class && p[2] == String.class) {
                        return (MoveResult) c.newInstance(applied, endTurn, message);
                    }
                }

                for (Method m : cls.getDeclaredMethods()) {
                    if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                    if (!cls.isAssignableFrom(m.getReturnType())) continue;

                    Class<?>[] p = m.getParameterTypes();
                    m.setAccessible(true);

                    if (p.length == 2 && p[0] == boolean.class && p[1] == boolean.class) {
                        return (MoveResult) m.invoke(null, applied, endTurn);
                    }
                    if (p.length == 3 && p[0] == boolean.class && p[1] == boolean.class && p[2] == String.class) {
                        return (MoveResult) m.invoke(null, applied, endTurn, message);
                    }
                }

                fail("Could not construct Game.MoveResult (no matching ctor/factory found).");
                return null;
            } catch (Exception e) {
                throw new RuntimeException("Failed to create MoveResult via reflection", e);
            }
        }

    }

    @Test
    void constructorShouldSetNameHandStockPileAndCreateFourDiscardPiles() {
        Hand hand = new Hand();
        StockPile stock = new StockPile();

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
    void setStockPileShouldReplaceStockPile() {
        Hand hand = new Hand();
        StockPile stock1 = new StockPile();
        StockPile stock2 = new StockPile();

        Player p = new TestPlayer("Bob", hand, stock1, List.of(new DummyMoves(true)));

        assertSame(stock1, p.getStockPile());
        p.setStockPile(stock2);
        assertSame(stock2, p.getStockPile());
    }

    @Test
    void makeMoveShouldStopWhenMoveEndsTurn() {
        FakeGame game = new FakeGame(null);

        Hand hand = new Hand();
        hand.addToHand(card(1));
        StockPile stock = new StockPile();

        Moves m1 = new DummyMoves(false);
        Moves m2 = new DummyMoves(true); // ends turn

        Player p = new TestPlayer("CPU", hand, stock, List.of(m1, m2));

        p.makeMove(game);

        assertEquals(2, game.applyMovesCallCount);
        assertSame(p, game.appliedPlayers.get(0));
        assertSame(p, game.appliedPlayers.get(1));

        assertSame(m1, game.appliedMoves.get(0));
        assertSame(m2, game.appliedMoves.get(1));

        // end turn causes refill
        assertEquals(1, game.refillHandCallCount);
    }

    @Test
    void makeMoveShouldContinueUntilEndTurnEvenIfFirstMovesDoNotEndTurn() {
        FakeGame game = new FakeGame(null);

        Hand hand = new Hand();
        hand.addToHand(card(1));
        StockPile stock = new StockPile();

        Moves m1 = new DummyMoves(false);
        Moves m2 = new DummyMoves(false);
        Moves m3 = new DummyMoves(true);

        Player p = new TestPlayer("CPU", hand, stock, List.of(m1, m2, m3));

        p.makeMove(game);

        assertEquals(3, game.applyMovesCallCount);
        assertSame(m1, game.appliedMoves.get(0));
        assertSame(m2, game.appliedMoves.get(1));
        assertSame(m3, game.appliedMoves.get(2));

        assertEquals(1, game.refillHandCallCount);
    }


    @Test
    void makeMoveShouldStopGracefullyWhenDetermineMoveReturnsNull() {
        FakeGame game = new FakeGame(null);

        Hand hand = new Hand();
        StockPile stock = new StockPile();

        List<Moves> scripted = new ArrayList<>();
        scripted.add(null);

        Player p = new TestPlayer("CPU", hand, stock, scripted);

        assertDoesNotThrow(() -> p.makeMove(game));

        assertEquals(1, game.applyMovesCallCount);
        assertNull(game.appliedMoves.get(0));

        assertEquals(1, game.refillHandCallCount);
    }
}

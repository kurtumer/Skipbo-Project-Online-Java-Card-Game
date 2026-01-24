package tests;

import local.model.Board;
import local.model.Card;
import local.model.Game;
import local.model.moves.CardMoves;
import local.model.moves.Moves;
import local.model.moves.StockMoves;
import local.model.players.NaiveStrategy;
import local.model.players.Player;
import local.model.piles.BuildPile;
import local.model.piles.DrawPile;
import local.model.piles.Hand;
import local.model.piles.StockPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;



public class NaiveStrategyTest {
    private NaiveStrategy strategy;


    private Card card(int number) {
        return new Card(number, Card.CardColor.RED);
    }

    private Card wild() {
        return new Card(0, Card.CardColor.WILD);
    }


    private static class TestBoard extends Board{
        private final BuildPile[] buildPiles;

        TestBoard(BuildPile... piles) {
            super(new DrawPile());
            this.buildPiles = piles;
        }

        @Override
        public BuildPile getBuildPile(int index) {
            if (index < 0) throw new IllegalArgumentException("index < 0 ");
            if (index >= buildPiles.length) return buildPiles[0];
            return buildPiles[index];
        }
    }

    private static class TestPlayer extends Player {
        public TestPlayer(String name, Hand hand, StockPile stockPile) {
            super(name, hand, stockPile);
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    private static class TestGame extends Game {
        private final Board board;

        TestGame(Board board, Player... players) {
            super(buildPlayers(players));
            this.board = board;
        }

        @Override
        public Board getBoard() {
            return board;
        }
    }

    @BeforeEach
    void setUp() {
        strategy = new NaiveStrategy();
    }

    private static List<Player> buildPlayers(Player... players) {
        List<Player> list = new java.util.ArrayList<>(List.of(players));
        if (list.size() < 2) {
            list.add(new TestPlayer("Dummy", new Hand(), new StockPile()));
        }
        return list;
    }

    @Test
    void getNameShouldReturnNaive() {
        assertEquals("Naive", strategy.getName());
    }

    @Test
    void prefersStockToBuild() {
        BuildPile buildPile = new BuildPile();
        buildPile.placeCard(card(1));

        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        StockPile stock = new StockPile();

        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Game game = new TestGame(board, player);
        TestSupport.clearPlayer(player);
        stock.addCardOnTop(card(2));
        Moves move = strategy.determineMove(game, player);

        StockMoves sm = assertInstanceOf(StockMoves.class, move);

        assertEquals('s', sm.getAction());
        assertEquals(0, sm.getBuildIndex());
    }

    @Test
    void prefersDiscardToBuildOverHand() {
        BuildPile buildPile = new BuildPile();
        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        StockPile stock = new StockPile();
        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Game game = new TestGame(board, player);
        TestSupport.clearPlayer(player);
        hand.addToHand(card(5));
        player.getDiscardPile(2).discard(card(1));
        Moves move = strategy.determineMove(game, player);

        CardMoves cm = assertInstanceOf(CardMoves.class, move);

        assertEquals('d', cm.getFromPile());
        assertEquals(2, cm.getFromIndex());
        assertEquals('b', cm.getToPile());
        assertEquals(0, cm.getToIndex());
    }

    @Test
    void prefersHandToBuildWhenStockAndDiscardFail() {
        BuildPile buildPile = new BuildPile();
        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        StockPile stock = new StockPile();
        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Game game = new TestGame(board, player);
        TestSupport.clearPlayer(player);
        hand.addToHand(card(1));
        Moves move = strategy.determineMove(game, player);

        CardMoves cm = assertInstanceOf(CardMoves.class, move);

        assertEquals('h', cm.getFromPile());
        assertEquals(1, cm.getFromIndex());
        assertEquals('b', cm.getToPile());
        assertEquals(0, cm.getToIndex());
    }

    @Test
    void endsTurnByDiscardingHighestNonWildToSmallestDiscardPile() {
        BuildPile buildPile = new BuildPile();
        for (int i = 1; i <= 12; i++) {
            buildPile.placeCard(card(i));
        }
        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        StockPile stock = new StockPile();
        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Game game = new TestGame(board, player);
        TestSupport.clearPlayer(player);
        hand.addToHand(wild());
        hand.addToHand(card(3));
        hand.addToHand(card(11));
        stock.addCardOnTop(card(7));
        player.getDiscardPile(1).discard(card(1));
        player.getDiscardPile(3).discard(card(2));
        player.getDiscardPile(3).discard(card(3));
        Moves move = strategy.determineMove(game, player);

        CardMoves cm = assertInstanceOf(CardMoves.class, move);

        assertEquals('h', cm.getFromPile());
        assertEquals(3, cm.getFromIndex());
        assertEquals('d', cm.getToPile());
        assertEquals(2, cm.getToIndex());
        assertTrue(cm.endTurn());

        Card chosen = hand.getCard(cm.getFromIndex());
        assertFalse(chosen.isWild());
        assertEquals(11, chosen.getCardNumber());
    }

}

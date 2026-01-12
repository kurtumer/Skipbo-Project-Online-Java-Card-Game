package Tests;

import Model.Board;
import Model.Card;
import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.NaiveStrategy;
import Model.Players.Player;
import Model.piles.BuildPile;
import Model.piles.DrawPile;
import Model.piles.Hand;
import Model.piles.StockPile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;



public class NaiveStrategyTest {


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
            if (index < 0) throw new IllegalArgumentException("index < 0");
            if (index >= buildPiles.length) return buildPiles[0];
            return buildPiles[index];
        }
    }

    private static class TestPlayer extends Player {
        public TestPlayer(String name, Hand hand, StockPile stockPile) {
            super(name, hand, stockPile);
        }

        @Override
        public Moves determineMove(Board board) {
            return null;
        }
    }

    private static class NoBuildMovesPile extends BuildPile {
        @Override
        public boolean canPlaceCard(Card c) {
            return false;
        }
    }


    @Test
    void getNameShouldReturnNaive() {
        assertEquals("Naive", new NaiveStrategy().getName());
    }

    @Test
    void prefersStockToBuild() {
        BuildPile buildPile = new BuildPile();
        buildPile.placeCard(card(1));

        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        StockPile stock = new StockPile();
        stock.addCardOnTop(card(2));

        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Moves move = new NaiveStrategy().determineMove(board, player);

        assertTrue(move instanceof StockMoves);
        StockMoves sm = (StockMoves) move;

        assertEquals('s', sm.getAction());
        assertEquals(0, sm.getBuildIndex());
    }

    @Test
    void prefersDiscardToBuildOverHand() {
        BuildPile buildPile = new BuildPile();
        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        hand.addToHand(card(5));

        StockPile stock = new StockPile();
        TestPlayer player = new TestPlayer("CPU", hand, stock);

        player.getDiscardPile(2).discard(card(1));

        Moves move = new NaiveStrategy().determineMove(board, player);

        assertTrue(move instanceof CardMoves);
        CardMoves cm = (CardMoves) move;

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
        hand.addToHand(card(1));

        StockPile stock = new StockPile();
        TestPlayer player = new TestPlayer("CPU", hand, stock);

        Moves move = new NaiveStrategy().determineMove(board, player);

        assertTrue(move instanceof CardMoves);
        CardMoves cm = (CardMoves) move;

        assertEquals('h', cm.getFromPile());
        assertEquals(1, cm.getFromIndex());
        assertEquals('b', cm.getToPile());
        assertEquals(0, cm.getToIndex());
    }

    @Test
    void endsTurnByDiscardingHighestNonWildToSmallestDiscardPile() {
        BuildPile buildPile = new NoBuildMovesPile();
        TestBoard board = new TestBoard(buildPile);

        Hand hand = new Hand();
        hand.addToHand(wild());
        hand.addToHand(card(3));
        hand.addToHand(card(11));

        StockPile stock = new StockPile();
        stock.addCardOnTop(card(7));

        TestPlayer player = new TestPlayer("CPU", hand, stock);

        player.getDiscardPile(1).discard(card(1));
        player.getDiscardPile(3).discard(card(2));
        player.getDiscardPile(3).discard(card(3));

        Moves move = new NaiveStrategy().determineMove(board, player);

        assertTrue(move instanceof CardMoves);
        CardMoves cm = (CardMoves) move;

        assertEquals('h', cm.getFromPile());
        assertEquals('d', cm.getToPile());
        assertEquals(2, cm.getToIndex());
        assertTrue(cm.endTurn());

        Card chosen = hand.getCard(cm.getFromIndex());
        assertFalse(chosen.isWild());
        assertEquals(11, chosen.getCardNumber());
    }

}

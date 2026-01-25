package tests;

import local.model.Board;
import local.model.Card;
import local.model.players.Player;
import local.model.piles.StockPile;

public final class TestSupport {
    private TestSupport() {
    }

    public static void clearPlayer(Player player) {
        player.getHand().clear();
        player.getStockPile().clear();
        for (int i = 1; i <= player.DISCARD_PILE_COUNT; i++) {
            player.getDiscardPile(i).clear();
        }
    }

    public static void setStockSize(StockPile pile, int count) {
        setStockSize(pile, count, Card.CardColor.RED);
    }

    public static void setStockSize(StockPile pile, int count, Card.CardColor color) {
        pile.clear();
        for (int i = 0; i < count; i++) {
            pile.draw(new Card(1, color));
        }
    }

    public static void buildToExpected(Board board, int pileIndex, int expectedValue) {
        if (expectedValue < 1 || expectedValue > 12) {
            throw new IllegalArgumentException("expectedValue must be in 1..12");
        }
        for (int i = 1; i < expectedValue; i++) {
            board.putCard(pileIndex, new Card(i, Card.CardColor.BLUE));
        }
    }
}

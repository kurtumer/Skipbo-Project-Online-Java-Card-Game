package Tests;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Players.Player;
import Local.Model.piles.StockPile;

public final class TestSupport {
    private TestSupport() {
    }

    public static void clearPlayer(Player player) {
        player.getHand().clear();
        player.getStockPile().clear();
        for (int i = 1; i <= player.SIZE; i++) {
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

package Tests;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.piles.DrawPile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoardTest {

    private Board board;

    @BeforeEach
    void setUp() {
        this.board = new Board(new DrawPile());
        board.getBuildPile(0).placeCard(new Card(1, Card.CardColor.YELLOW));
        board.getBuildPile(0).placeCard(new Card(2, Card.CardColor.YELLOW));
        board.getBuildPile(0).placeCard(new Card(3, Card.CardColor.YELLOW));

        board.getBuildPile(1).placeCard(new Card(1, Card.CardColor.YELLOW));
        board.getBuildPile(1).placeCard(new Card(2, Card.CardColor.RED));
        board.getBuildPile(1).placeCard(new Card(3, Card.CardColor.YELLOW));

        board.getBuildPile(2).placeCard(new Card(1, Card.CardColor.YELLOW));
        board.getBuildPile(2).placeCard(new Card(2, Card.CardColor.YELLOW));
        board.getBuildPile(2).placeCard(new Card(3, Card.CardColor.BLUE));

        board.getBuildPile(3).placeCard(new Card(1, Card.CardColor.YELLOW));
        board.getBuildPile(3).placeCard(new Card(2, Card.CardColor.YELLOW));
        board.getBuildPile(3).placeCard(new Card(3, Card.CardColor.BLUE));
    }

    @Test
    void testDeepCopy() {
        Board copy = board.deepCopy();

        assertEquals(board.getBuildPile(0).peekTopCard(), copy.getBuildPile(0).peekTopCard());
        assertEquals(board.getBuildPile(1).peekTopCard(), copy.getBuildPile(1).peekTopCard());
        assertEquals(board.getBuildPile(2).peekTopCard(), copy.getBuildPile(2).peekTopCard());
        assertEquals(board.getBuildPile(3).peekTopCard(), copy.getBuildPile(3).peekTopCard());

        copy.getBuildPile(1).placeCard(new Card(4, Card.CardColor.YELLOW));

        assertTrue(copy.getBuildPile(1).size() > board.getBuildPile(1).size());

    }

    @Test
    void putCardPlacesCardWhenLegal() {
        Board fresh = new Board(new DrawPile());
        Card card = new Card(1, Card.CardColor.RED);

        assertTrue(fresh.putCard(0, card));
        assertEquals(1, fresh.getBuildPile(0).size());
        assertEquals(1, fresh.getBuildPile(0).peekTopCard().getCardNumber());
    }

    @Test
    void putCardRejectsIllegalCard() {
        Board fresh = new Board(new DrawPile());

        assertFalse(fresh.putCard(0, new Card(2, Card.CardColor.RED)));
        assertEquals(0, fresh.getBuildPile(0).size());
    }
}

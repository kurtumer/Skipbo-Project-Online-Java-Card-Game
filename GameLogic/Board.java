package GameLogic;

import java.util.*;

public class Board {
    public static final int SIZE = 4; // Size of the playing board

    private List<BuildPile> buildPiles;
    private Deck deck;

    public Board(Deck deck) {

        this.deck = deck;
    }


    public Board deepCopy() {
        return null;
    }

    public Deck getDeck() {
        return deck;
    }


}

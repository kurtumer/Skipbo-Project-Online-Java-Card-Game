package GameLogic;

import java.util.*;

public class Board {
    public static final int SIZE = 4; // Size of the playing board

    private List<List<Card>> fields;
    private Deck deck;

    public Board(Deck deck) {
        fields = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            fields.add(new ArrayList<Card>());
        }

        this.deck = deck;
    }

    public Board deepCopy() {
        Board copy = new Board(this.deck);
        copy.fields.addAll(fields);
        return copy;
    }

    public Deck getDeck() {
        return deck;
    }


}

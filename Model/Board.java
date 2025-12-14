package Model;

import Model.piles.BuildPile;
import Model.piles.Pile;

import java.util.*;

public class Board {
    public static final int SIZE = 4; // Size of the playing board

    private final List<BuildPile> buildPiles=  new ArrayList<>();
    private Pile pile;

    public Board(Pile pile) {
        this.pile = pile;
        for (int i = 0; i < SIZE; i++) {
            buildPiles.add(new BuildPile());

        }
    }


    public Board deepCopy() {

        return null;
    }

    public Pile getPile() {
        return pile;
    }

    public void putCard(int pileIndex, Card card) {
        if (buildPiles.get(pileIndex).canPlaceCard(card)) {
            buildPiles.get(pileIndex).placeCard(card);
        }
    }




}

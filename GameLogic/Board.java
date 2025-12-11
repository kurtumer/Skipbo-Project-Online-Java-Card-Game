package GameLogic;

import java.util.*;

public class Board {
    public static final int SIZE = 4; // Size of the playing board

    private List<BuildPile> buildPiles;
    private Pile pile;

    public Board(Pile pile) {

        this.pile = pile;
    }


    public Board deepCopy() {
        return null;
    }

    public Pile getPile() {
        return pile;
    }


}

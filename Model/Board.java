package Model;

import Model.piles.BuildPile;
import Model.piles.DrawPile;

import java.util.*;

public class Board {
    public static final int BUILD_PILE_COUNT = 4; // Size of the playing board

    private final List<BuildPile> buildPiles=  new ArrayList<>();
    private DrawPile drawPile;

    public Board(DrawPile drawPile) {
        this.drawPile = Objects.requireNonNull(drawPile, "drawPile");
        for (int i = 0; i < BUILD_PILE_COUNT; i++) {
            buildPiles.add(new BuildPile());
        }
    }

    // private constructor used only for deepCopy
    private Board(DrawPile drawPile, List<BuildPile> buildPiles) {
        this.drawPile = Objects.requireNonNull(drawPile, "drawPile");
        this.buildPiles.addAll(Objects.requireNonNull(buildPiles, "buildPiles"));
    }

    /**
     * deepCopy of the board
     * @return deepCopy of the board (draw pile copy + buildpiles copy)
     */

    public Board deepCopy() {
        DrawPile drawCopy = drawPile.deepCopy();

        List<BuildPile> buildCopies = new ArrayList<>();
        for (BuildPile bp : buildPiles) {
            buildCopies.add(bp.deepCopy());
        }

        return new Board(drawCopy, buildCopies);
    }

    public DrawPile getDrawPile() {
        return drawPile;
    }

    public void putCard(int pileIndex, Card card) {
        if (buildPiles.get(pileIndex).canPlaceCard(card)) {
            buildPiles.get(pileIndex).placeCard(card);
        }
    }

}

package Local.Model;

import Local.Model.exceptions.BuildPileIndexOutOfRangeException;
import Local.Model.piles.BuildPile;
import Local.Model.piles.CompletedPile;
import Local.Model.piles.DrawPile;

import java.util.*;


public class Board {
    public static final int BUILD_PILE_COUNT = 4; // Size of the playing board

    private final List<BuildPile> buildPiles =  new ArrayList<>();
    private final DrawPile drawPile;
    private final CompletedPile completedPile;

    /**
     * Constructor
     * @param drawPile
     * creates 4 new buildPile objects
     */
    public Board(DrawPile drawPile) {
        this.drawPile = Objects.requireNonNull(drawPile, "drawPile");
        this.completedPile = new CompletedPile();
        for (int i = 0; i < BUILD_PILE_COUNT; i++) {
            buildPiles.add(new BuildPile());
        }
    }

    // private constructor used only for deepCopy
    private Board(DrawPile drawPile, List<BuildPile> buildPiles, CompletedPile completedPile) {
        this.drawPile = Objects.requireNonNull(drawPile, "drawPile");
        this.buildPiles.addAll(Objects.requireNonNull(buildPiles, "buildPiles"));
        this.completedPile = Objects.requireNonNull(completedPile, "completedPile");
    }


    /**
     * deepCopy of the board
     * @return deepCopy of the board (draw pile copy + buildpiles copy)
     */

    public Board deepCopy() {
        DrawPile drawCopy = drawPile.deepCopy();
        CompletedPile completedCopy = completedPile.deepCopy();

        List<BuildPile> buildCopies = new ArrayList<>();
        for (BuildPile bp : buildPiles) {
            buildCopies.add(bp.deepCopy());
        }

        return new Board(drawCopy, buildCopies, completedCopy);
    }


    /**
     * getter for DrawPile in the board
     * @return
     */
    public List<Card> getDrawPile() {
        return Collections.unmodifiableList(drawPile.getPile());
    }

    /**
     * getter for CompletedPile in the board
     * @return
     */
    public List<Card> getCompletedPile() {
        return Collections.unmodifiableList(completedPile.getPile());
    }

    /** Clears the draw pile (primarily for tests). */
    public void clearDrawPile() {
        drawPile.clear();
    }

    /** Replaces the draw pile contents with the provided cards in order. */
    public void replaceDrawPile(List<Card> cards) {
        Objects.requireNonNull(cards, "cards");
        drawPile.clear();
        List<Card> snapshot = new ArrayList<>(cards);
        for (Card card : snapshot) {
            drawPile.draw(card);
        }
    }

    /** Replaces the completed pile contents with the provided cards in order. */
    public void replaceCompletedPile(List<Card> cards) {
        Objects.requireNonNull(cards, "cards");
        completedPile.clear();
        List<Card> snapshot = new ArrayList<>(cards);
        for (Card card : snapshot) {
            completedPile.draw(card);
        }
    }

    /** @return true if placed, false if illegal */
    public boolean putCard(int pileIndex, Card card) {
        Objects.requireNonNull(card, "card");
        checkIndex(pileIndex);

        BuildPile bp = buildPiles.get(pileIndex);
        if (!bp.canPlaceCard(card)) return false;

        bp.placeCard(card);
        if (bp.isComplete()) {
            recycleBuildPile(bp);
        }
        return true;
    }


    public BuildPile getBuildPile(int index) {
        checkIndex(index);
        return buildPiles.get(index);
    }
    private void checkIndex(int idx) {
        if (idx < 0 || idx >= buildPiles.size()) {
            throw new BuildPileIndexOutOfRangeException("Build pile index out of range: " + idx);
        }
    }

    public Card removeLastDrawPile() {
        return draw();
    }

    /** Transfers a completed build pile into the completed pile. */
    private void recycleBuildPile(BuildPile bp) {
        bp.moveAllTo(completedPile);
    }

    /** Draw a card from the draw pile or return null if none left. */
    public Card draw() {
        if (drawPile.isEmpty() && !completedPile.isEmpty()) {
            drawPile.refillFrom(completedPile);
        }
        return drawPile.takeTopCard();
    }

    public int getCompletedPileSize() {
        return completedPile.size();
    }

}

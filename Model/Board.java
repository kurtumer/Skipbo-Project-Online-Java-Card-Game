package Model;

import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.Player;
import Model.piles.BuildPile;
import Model.piles.DrawPile;

import java.util.*;

public class Board {
    public static final int BUILD_PILE_COUNT = 4; // Size of the playing board

    private final List<BuildPile> buildPiles=  new ArrayList<>();
    private final DrawPile drawPile;

    /**
     * Constructor
     * @param drawPile
     * creates 4 new buildPile objects
     */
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


    /**
     * getter for DrawPile in the board
     * @return
     */
    public DrawPile getDrawPile() {
        return drawPile;
    }

    /** @return true if placed, false if illegal */
    public boolean putCard(int pileIndex, Card card) {
        Objects.requireNonNull(card, "card");
        checkIndex(pileIndex);

        BuildPile bp = buildPiles.get(pileIndex);
        if (!bp.canPlaceCard(card)) return false;

        bp.placeCard(card);
        return true;
    }


    public BuildPile getBuildPile(int index) {
        checkIndex(index);
        return buildPiles.get(index);
    }
    private void checkIndex(int idx) {
        if (idx < 0 || idx >= buildPiles.size()) {
            throw new IllegalArgumentException("Build pile index out of range: " + idx);
        }
    }

    /**
     * Method that applies moves to the board
     * @param moves
     */
    public void applyMoves(List<Moves> moves, Player currentPlayer){
        for (Moves move : moves) {
            if (move instanceof StockMoves) {
                //for now consider that all moves valid, later implement validators and checkers, here playCard isnt safe
                putCard((((StockMoves) move).getBuildIndex()), currentPlayer.getStockPile().playCard());
            }
            if (move instanceof CardMoves) {
                char fromWhat = ((CardMoves) move).getFromPile();
                char toWhat = ((CardMoves) move).getToPile();

                //Switch case of possible moves
                switch (fromWhat) {
                    case 'h': //Hand
                        switch (toWhat) {
                            case 'd': //To discard pile
                                //endturn
                                currentPlayer.getDiscardPile(((CardMoves) move).getToIndex()).addCardOnTop(currentPlayer.getHand().getCard(((CardMoves) move).getFromIndex()));
                                break;

                            case 'b':
                                putCard(((CardMoves) move).getToIndex(), currentPlayer.getHand().getCard(((CardMoves) move).getFromIndex()));
                                break;
                        }
                    case 'd': // From discard pile

                        putCard(((CardMoves) move).getToIndex(), currentPlayer.getDiscardPile(((CardMoves) move).getFromIndex()).takeTop());
                        break;
                }
            }
        }
    }
}

package Model;

import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.Players.Player;
import Model.piles.BuildPile;
import Model.piles.DiscardPile;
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
    //TODO: rewrite a bit based on new implemented methods for validation
    public void applyMoves(List<Moves> moves, Player p) {
        for (Moves move : moves) {

            // null = stop (no move)
            if (move == null) return;

            // ---------- Stock -> Build ----------
            if (move instanceof StockMoves sm) {
                int b = sm.getBuildIndex();      // NOTE: your Board build piles are 0-based (0..3). Make sure Moves uses same.
                BuildPile buildPile = getBuildPile(b); // Later: if b is wrong, getBuildPile throws IllegalArgumentException (or your custom one)

                // look at top stock card first (don’t remove it yet)
                Card top = p.getStockPile().peekTopCard();

                // Later: if stock is empty but a stock move is requested -> throw custom InvalidMoveException
                // or end cuz it's a winner
                if (top == null) continue;

                // if it can’t be placed, do nothing (or throw)
                // Later: replace "continue" with throwing your custom IllegalMoveException (wrong card for build pile)
                if (!buildPile.canPlaceCard(top)) continue;

                // now remove the stock card and place it
                Card c = p.getStockPile().playCard(); // Later: should never be null because we peeked; if null -> throw (state bug)
                buildPile.placeCard(c);               // Later: placeCard already throws IllegalArgumentException if illegal
                continue;
            }

            // ---------- Hand/Discard moves ----------
            if (move instanceof CardMoves cm) {
                char from = cm.getFromPile(); // Later: validate allowed values ('h','d') in move creation OR throw here
                char to = cm.getToPile();     // Later: validate allowed values ('b','d') in move creation OR throw here

                switch (from) {

                    // ----- From Hand -----
                    case 'h': {
                        if (to == 'd') {
                            // hand -> discard ends the turn

                            // Later: takeCard will throw if index out of range -> can wrap/convert to your own exception
                            Card c = p.getHand().takeCard(cm.getFromIndex());

                            // NOTE: getDiscardPile expects 1-based (1..4) in your Player code.
                            // Later: unify indices (prefer 0-based everywhere) OR convert indices here.
                            p.getDiscardPile(cm.getToIndex()).discard(c);

                            return; // end turn (rule)
                        }

                        if (to == 'b') {
                            // hand -> build

                            int buildIndex = cm.getToIndex(); // NOTE: must match Board indexing (0..3)
                            var buildPile = getBuildPile(buildIndex);

                            // check the card first (don’t remove it yet)
                            // Later: getCard/takeCard are 1-based in your Hand -> keep consistent with Moves
                            Card peek = p.getHand().getCard(cm.getFromIndex());

                            // peek should never be null if getCard validates; keep this if you want extra safety.
                            if (peek == null) break;

                            // Later: instead of break, throw your custom IllegalMoveException (cannot place on build)
                            if (!buildPile.canPlaceCard(peek)) break;

                            // now remove from hand and place on build pile
                            Card c = p.getHand().takeCard(cm.getFromIndex());
                            buildPile.placeCard(c);
                            break;
                        }

                        // Unknown target
                        // Later: replace with your custom exception (e.g., InvalidMoveException)
                        throw new IllegalArgumentException("Unknown 'to' pile from hand: " + to);
                    }

                    // ----- From Discard -----
                    case 'd': {
                        // NOTE: getDiscardPile expects 1-based (1..4)
                        // Later: unify indexing or convert here.
                        DiscardPile dp = p.getDiscardPile(cm.getFromIndex());
                        BuildPile buildPile = getBuildPile(cm.getToIndex());

                        // check the top discard card first (don’t remove it yet)
                        Card top = dp.peekTopCard();

                        // Later: if discard is empty but move requested -> throw your custom InvalidMoveException
                        if (top == null) break;

                        // Later: instead of break, throw your custom IllegalMoveException
                        if (!buildPile.canPlaceCard(top)) break;

                        // now take it and place it
                        Card c = dp.takeTop(); // After peek, should not be null; if null -> throw (state bug)
                        buildPile.placeCard(c);
                        break;
                    }
                    default:
                        // TODO: replace with your custom exception (e.g., InvalidMoveException)
                        throw new IllegalArgumentException("Unknown 'from' pile: " + from);
                }
            }
            // Else: if a move type is unknown -> throw your custom exception.
        }
    }


    // TODO: write validators of moves and check moves in Player makeMove!



}

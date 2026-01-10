package Model.Players;

import Model.Board;
import Model.Card;
import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.piles.BuildPile;
import Model.piles.Hand;

import java.lang.ref.PhantomReference;


public class NaiveStrategy implements Strategy{

    private static final String NAME = "Naive";
    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Moves determineMove(Board board, Player player) {
        // If hand is empty, nothing we can do here, hui

        Hand hand = player.getHand();

        if (hand.isEmpty()) {
            return null;
        }

        // 1) HAND -> BUILD

        for (int handIndex1based = 1; handIndex1based <= hand.size(); handIndex1based++) {
            Card card = hand.getCard(handIndex1based);

            for (int buildIndex0based = 0; buildIndex0based < Board.BUILD_PILE_COUNT; buildIndex0based++) {
                BuildPile pile = board.getBuildPile(buildIndex0based);

                if (pile.canPlaceCard(card)) {
                    // from hand to build
                    // fromIndex: 1-based (hand)
                    // toIndex: 0-based (build pile)
                    return new CardMoves('h', handIndex1based, 'b', buildIndex0based);
                }
            }
        }

        // 2) No hand->build possible -> END TURN by discarding one hand card


        return new CardMoves('h', 1, 'd', 1);
    }
    }


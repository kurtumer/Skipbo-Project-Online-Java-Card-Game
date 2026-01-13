package Local.Model.Players;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Moves.CardMoves;
import Local.Model.Moves.Moves;
import Local.Model.Moves.StockMoves;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SmartStrategy implements Strategy {
    private static final String NAME = "Smart";
    private static final int MAX_NUMBER = 12;
    private static final int COPIES_PER_NUMBER = 12;
    private static final int TOTAL_WILDS = 18;
    private static final int TOTAL_CARDS = COPIES_PER_NUMBER * MAX_NUMBER + TOTAL_WILDS;

    private final Set<Card> seenCards = new HashSet<>();
    private final int[] seenNumbers = new int[MAX_NUMBER + 1];
    private int seenWild;

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Moves determineMove(Game game, Player player) {
        observeVisibleCards(game, player);

        List<MoveCandidate> candidates = new ArrayList<>();
        Board board = game.getBoard();

        addStockMoves(game, player, board, candidates);
        addDiscardMoves(game, player, board, candidates);
        addHandMoves(game, player, board, candidates);

        if (!candidates.isEmpty()) {
            return pickBestCandidate(candidates);
        }

        return chooseDiscardMove(game, player);
    }

    private void addStockMoves(Game game, Player player, Board board, List<MoveCandidate> candidates) {
        Card stockTop = player.getStockPile().peekTopCard();
        if (stockTop == null) {
            return;
        }

        int[] expected = expectedNextValues(board);
        for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
            BuildPile bp = board.getBuildPile(b);
            if (!bp.canPlaceCard(stockTop)) {
                continue;
            }
            int expectedAfter = nextExpected(expected[b]);
            double score = 1000.0;

            if (player.getStockPile().size() == 1) {
                score += 10000.0;
            }

            score += continuationScore(expectedAfter);
            score += blockOpponentScore(game, player, expected[b], expectedAfter);
            score += 20.0 * estimateNextMoveCount(game, player, b, true, -1, -1);

            candidates.add(new MoveCandidate(new StockMoves('s', b), score));
        }
    }

    private void addDiscardMoves(Game game, Player player, Board board, List<MoveCandidate> candidates) {
        int[] expected = expectedNextValues(board);
        for (int d = 1; d <= player.SIZE; d++) {
            DiscardPile dp = player.getDiscardPile(d);
            Card top = dp.peekTopCard();
            if (top == null) {
                continue;
            }
            for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
                BuildPile bp = board.getBuildPile(b);
                if (!bp.canPlaceCard(top)) {
                    continue;
                }
                int expectedAfter = nextExpected(expected[b]);
                double score = 600.0;
                score += continuationScore(expectedAfter);
                score += blockOpponentScore(game, player, expected[b], expectedAfter);
                score += 15.0 * estimateNextMoveCount(game, player, b, false, -1, d);

                candidates.add(new MoveCandidate(new CardMoves('d', d, 'b', b), score));
            }
        }
    }

    private void addHandMoves(Game game, Player player, Board board, List<MoveCandidate> candidates) {
        Hand hand = player.getHand();
        if (hand.isEmpty()) {
            return;
        }

        int[] expected = expectedNextValues(board);
        for (int h = 1; h <= hand.size(); h++) {
            Card card = hand.getCard(h);
            for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
                BuildPile bp = board.getBuildPile(b);
                if (!bp.canPlaceCard(card)) {
                    continue;
                }

                int expectedAfter = nextExpected(expected[b]);
                double score = 400.0;
                score += continuationScore(expectedAfter);
                score += blockOpponentScore(game, player, expected[b], expectedAfter);
                score += 12.0 * estimateNextMoveCount(game, player, b, false, h, -1);

                if (card.isWild()) {
                    score -= 50.0;
                }

                candidates.add(new MoveCandidate(new CardMoves('h', h, 'b', b), score));
            }
        }
    }

    private Moves chooseDiscardMove(Game game, Player player) {
        Hand hand = player.getHand();
        if (hand.isEmpty()) {
            return null;
        }

        int[] expected = expectedNextValues(game.getBoard());
        double bestScore = Double.NEGATIVE_INFINITY;
        int bestHandIndex = 1;
        int bestDiscardIndex = 1;

        for (int h = 1; h <= hand.size(); h++) {
            Card card = hand.getCard(h);
            double usefulness = usefulnessScore(card, expected);

            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                Card top = dp.peekTopCard();
                double topUsefulness = top == null ? -1000.0 : usefulnessScore(top, expected);

                double penalty = Math.max(0.0, topUsefulness - usefulness) * 2.0;
                double score = -usefulness - penalty - dp.size();

                if (score > bestScore) {
                    bestScore = score;
                    bestHandIndex = h;
                    bestDiscardIndex = d;
                }
            }
        }

        return new CardMoves('h', bestHandIndex, 'd', bestDiscardIndex);
    }

    private Moves pickBestCandidate(List<MoveCandidate> candidates) {
        MoveCandidate best = candidates.get(0);
        for (int i = 1; i < candidates.size(); i++) {
            MoveCandidate c = candidates.get(i);
            if (c.score > best.score) {
                best = c;
            }
        }
        return best.move;
    }

    private int estimateNextMoveCount(Game game, Player player, int buildIndexPlayed, boolean usedStock,
                                      int usedHandIndex, int usedDiscardIndex) {
        int[] expected = expectedNextValues(game.getBoard());
        if (buildIndexPlayed >= 0) {
            expected[buildIndexPlayed] = nextExpected(expected[buildIndexPlayed]);
        }

        int count = 0;
        if (!usedStock) {
            Card stockTop = player.getStockPile().peekTopCard();
            if (canPlaceOnAnyBuild(stockTop, expected)) {
                count++;
            }
        }

        Hand hand = player.getHand();
        for (int i = 1; i <= hand.size(); i++) {
            if (i == usedHandIndex) {
                continue;
            }
            if (canPlaceOnAnyBuild(hand.getCard(i), expected)) {
                count++;
            }
        }

        for (int d = 1; d <= player.SIZE; d++) {
            if (d == usedDiscardIndex) {
                continue;
            }
            DiscardPile dp = player.getDiscardPile(d);
            if (canPlaceOnAnyBuild(dp.peekTopCard(), expected)) {
                count++;
            }
        }

        return count;
    }

    private boolean canPlaceOnAnyBuild(Card card, int[] expected) {
        if (card == null) {
            return false;
        }
        if (card.isWild()) {
            return true;
        }
        int value = card.getCardNumber();
        for (int exp : expected) {
            if (value == exp) {
                return true;
            }
        }
        return false;
    }

    private double continuationScore(int expectedValue) {
        if (expectedValue < 1 || expectedValue > MAX_NUMBER) {
            return 0.0;
        }
        int remaining = remainingOf(expectedValue) + remainingWild();
        int remainingUnknown = remainingUnknownCards();
        if (remainingUnknown <= 0) {
            return 0.0;
        }
        return (100.0 * remaining) / remainingUnknown;
    }

    private double blockOpponentScore(Game game, Player self, int expectedBefore, int expectedAfter) {
        double score = 0.0;
        if (expectedBefore >= 1 && expectedBefore <= MAX_NUMBER) {
            score += 40.0 * countOpponentsNeeding(game, self, expectedBefore);
        }
        if (expectedAfter >= 1 && expectedAfter <= MAX_NUMBER) {
            score -= 20.0 * countOpponentsNeeding(game, self, expectedAfter);
        }
        return score;
    }

    private int countOpponentsNeeding(Game game, Player self, int value) {
        int count = 0;
        for (Player p : game.getPlayers()) {
            if (p == self) {
                continue;
            }
            Card stockTop = p.getStockPile().peekTopCard();
            if (matchesValue(stockTop, value)) {
                count++;
            }
            for (int d = 1; d <= p.SIZE; d++) {
                Card top = p.getDiscardPile(d).peekTopCard();
                if (matchesValue(top, value)) {
                    count++;
                }
            }
        }
        return count;
    }

    private boolean matchesValue(Card card, int value) {
        return card != null && !card.isWild() && card.getCardNumber() == value;
    }

    private double usefulnessScore(Card card, int[] expected) {
        if (card == null) {
            return -1000.0;
        }
        if (card.isWild()) {
            return 1000.0;
        }

        int value = card.getCardNumber();
        int minDistance = Integer.MAX_VALUE;
        for (int exp : expected) {
            if (value < exp) {
                continue;
            }
            minDistance = Math.min(minDistance, value - exp);
        }

        double score;
        if (minDistance == 0) {
            score = 800.0;
        } else if (minDistance <= 2) {
            score = 600.0 - minDistance * 50.0;
        } else if (minDistance <= 5) {
            score = 400.0 - minDistance * 20.0;
        } else {
            score = 100.0 - minDistance * 5.0;
        }

        score -= remainingOf(value) * 2.0;
        return score;
    }

    private int[] expectedNextValues(Board board) {
        int[] expected = new int[Board.BUILD_PILE_COUNT];
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            expected[i] = board.getBuildPile(i).expectedNextValue();
            if (expected[i] > MAX_NUMBER) {
                expected[i] = 1;
            }
        }
        return expected;
    }

    private int nextExpected(int currentExpected) {
        int next = currentExpected + 1;
        return next > MAX_NUMBER ? 1 : next;
    }

    private int remainingOf(int value) {
        int remaining = COPIES_PER_NUMBER - seenNumbers[value];
        return Math.max(0, remaining);
    }

    private int remainingWild() {
        int remaining = TOTAL_WILDS - seenWild;
        return Math.max(0, remaining);
    }

    private int remainingUnknownCards() {
        int remaining = TOTAL_CARDS - seenCards.size();
        return Math.max(0, remaining);
    }

    private void observeVisibleCards(Game game, Player self) {
        Board board = game.getBoard();
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            for (Card card : board.getBuildPile(i).getPile()) {
                recordCard(card);
            }
        }

        for (Player player : game.getPlayers()) {
            for (int d = 1; d <= player.SIZE; d++) {
                for (Card card : player.getDiscardPile(d).getPile()) {
                    recordCard(card);
                }
            }
            recordCard(player.getStockPile().peekTopCard());
        }

        for (Card card : self.getHand().getPile()) {
            recordCard(card);
        }

        // TODO: Monte Carlo rollouts.
        // To implement this, create a public game copy, randomize all unseen cards,
        // simulate several move sequences, and choose the move with the best average score.
        // This requires a full move generator and a Game/Board deep copy that preserves hidden cards.
    }

    private void recordCard(Card card) {
        if (card == null) {
            return;
        }
        if (seenCards.add(card)) {
            if (card.isWild()) {
                seenWild++;
            } else {
                int number = card.getCardNumber();
                if (number >= 1 && number <= MAX_NUMBER) {
                    seenNumbers[number]++;
                }
            }
        }
    }

    private static class MoveCandidate {
        private final Moves move;
        private final double score;

        private MoveCandidate(Moves move, double score) {
            this.move = move;
            this.score = score;
        }
    }
}

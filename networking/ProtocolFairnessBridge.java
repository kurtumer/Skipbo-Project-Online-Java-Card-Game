package networking;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Players.Player;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.DrawPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Builds a protocol-fair game view for server-side bots (no hidden info).
 */
public final class ProtocolFairnessBridge {
    private static final int MAX_NUMBER = 12;
    private static final int COPIES_PER_NUMBER = 12;
    private static final int TOTAL_WILDS = 18;
    private static final Card[] NUMBER_POOL = new Card[MAX_NUMBER + 1];
    private static final Card WILD_CARD = new Card(-1, Card.CardColor.WILD);

    static {
        for (int i = 1; i <= MAX_NUMBER; i++) {
            NUMBER_POOL[i] = new Card(i, Card.CardColor.RED);
        }
    }

    private final Game game;
    private final String botName;

    public ProtocolFairnessBridge(Game game, String botName) {
        this.game = Objects.requireNonNull(game, "game");
        this.botName = Objects.requireNonNull(botName, "botName");
    }

    public EnhancedFairView createFairView() {
        Board board = new Board(new DrawPile());
        populateBuildPiles(board);

        VisibleTally tally = tallyVisible();
        List<Card> unknownPool = buildUnknownPool(tally);

        List<Player> fairPlayers = new ArrayList<>();
        Map<String, Integer> scores = new HashMap<>();
        Player fairSelf = null;
        for (Player original : game.getPlayers()) {
            FairPlayer copy = new FairPlayer(original.getName());
            scores.put(original.getName(), game.getScore(original));
            boolean isSelf = original.getName().equals(botName);
            copyDiscards(original, copy, isSelf);
            copyHand(original, copy, isSelf, unknownPool);
            copyStock(original, copy, isSelf, unknownPool);
            fairPlayers.add(copy);
            if (isSelf) {
                fairSelf = copy;
            }
        }

        int completedSize = game.getBoard().getCompletedPileSize();
        if (completedSize > 0) {
            List<Card> completed = new ArrayList<>(completedSize);
            for (int i = 0; i < completedSize; i++) {
                completed.add(drawUnknown(unknownPool));
            }
            board.replaceCompletedPile(completed);
        }

        board.replaceDrawPile(unknownPool);
        Game fairGame = Game.createSimulation(
                fairPlayers,
                board,
                game.getCurrentPlayerIndex(),
                scores
        );
        return new EnhancedFairView(
                fairGame,
                fairSelf,
                Arrays.copyOf(tally.numbers, tally.numbers.length),
                tally.wild,
                tally.total
        );
    }

    private void populateBuildPiles(Board board) {
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            BuildPile source = game.getBuildPile(i);
            int size = source.size();
            for (int value = 1; value <= size; value++) {
                board.putCard(i, NUMBER_POOL[value]);
            }
        }
    }

    private void copyDiscards(Player original, FairPlayer target, boolean isSelf) {
        for (int d = 1; d <= original.SIZE; d++) {
            DiscardPile dst = target.getDiscardPile(d);
            dst.clear();
            DiscardPile src = original.getDiscardPile(d);
            if (isSelf) {
                for (Card card : src.getPile()) {
                    dst.discard(copyCard(card));
                }
            } else {
                for (Card card : src.getPile()) {
                    dst.discard(copyCard(card));
                }
            }
        }
    }

    private void copyHand(Player original, FairPlayer target, boolean isSelf, List<Card> unknownPool) {
        Hand hand = target.getHand();
        hand.clear();
        if (isSelf) {
            for (Card card : original.getHand().getPile()) {
                hand.draw(copyCard(card));
            }
        } else {
            int count = original.getHand().size();
            for (int i = 0; i < count; i++) {
                hand.draw(drawUnknown(unknownPool));
            }
        }
    }

    private void copyStock(Player original, FairPlayer target, boolean isSelf, List<Card> unknownPool) {
        StockPile stock = target.getStockPile();
        stock.clear();
        int size = original.getStockPile().size();
        if (size <= 0) {
            return;
        }
        int hidden = Math.max(0, size - 1);
        for (int i = 0; i < hidden; i++) {
            stock.draw(drawUnknown(unknownPool));
        }
        Card top = original.getStockPile().peekTopCard();
        stock.draw(copyCard(top));
    }

    private Card drawUnknown(List<Card> pool) {
        if (!pool.isEmpty()) {
            return pool.remove(pool.size() - 1);
        }
        return WILD_CARD;
    }

    private Card copyCard(Card card) {
        if (card == null) {
            return null;
        }
        if (card.isWild()) {
            return WILD_CARD;
        }
        int number = card.getCardNumber();
        if (number >= 1 && number <= MAX_NUMBER) {
            return NUMBER_POOL[number];
        }
        return new Card(card.getCardNumber(), card.getCardColor());
    }

    private VisibleTally tallyVisible() {
        VisibleTally tally = new VisibleTally();
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            for (Card card : game.getBuildPile(i).getPile()) {
                tally.record(card);
            }
        }
        for (Player player : game.getPlayers()) {
            for (int d = 1; d <= player.SIZE; d++) {
                for (Card card : player.getDiscardPile(d).getPile()) {
                    tally.record(card);
                }
            }
            tally.record(player.getStockPile().peekTopCard());
        }
        for (Player player : game.getPlayers()) {
            if (player.getName().equals(botName)) {
                for (Card card : player.getHand().getPile()) {
                    tally.record(card);
                }
                break;
            }
        }
        return tally;
    }

    private List<Card> buildUnknownPool(VisibleTally tally) {
        int[] remainingNumbers = new int[MAX_NUMBER + 1];
        Arrays.fill(remainingNumbers, COPIES_PER_NUMBER);
        int remainingWild = TOTAL_WILDS;

        for (int value = 1; value <= MAX_NUMBER; value++) {
            remainingNumbers[value] = Math.max(0, remainingNumbers[value] - tally.numbers[value]);
        }
        remainingWild = Math.max(0, remainingWild - tally.wild);

        int total = remainingWild;
        for (int value = 1; value <= MAX_NUMBER; value++) {
            total += remainingNumbers[value];
        }
        List<Card> pool = new ArrayList<>(total);
        for (int value = 1; value <= MAX_NUMBER; value++) {
            for (int i = 0; i < remainingNumbers[value]; i++) {
                pool.add(NUMBER_POOL[value]);
            }
        }
        for (int i = 0; i < remainingWild; i++) {
            pool.add(WILD_CARD);
        }
        java.util.Collections.shuffle(pool, ThreadLocalRandom.current());
        return pool;
    }

    public static final class EnhancedFairView {
        public final Game game;
        public final Player self;
        public final int[] seenNumbers;
        public final int seenWild;
        public final int seenTotal;

        private EnhancedFairView(Game game, Player self, int[] seenNumbers, int seenWild, int seenTotal) {
            this.game = game;
            this.self = self;
            this.seenNumbers = seenNumbers;
            this.seenWild = seenWild;
            this.seenTotal = seenTotal;
        }
    }

    private static final class FairPlayer extends Player {
        private FairPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Local.Model.Moves.Moves determineMove(Game game) {
            return null;
        }
    }

    private static final class VisibleTally {
        final int[] numbers = new int[MAX_NUMBER + 1];
        int wild;
        int total;

        void record(Card card) {
            if (card == null) {
                return;
            }
            if (card.isWild()) {
                wild++;
                total++;
                return;
            }
            int number = card.getCardNumber();
            if (number >= 1 && number <= MAX_NUMBER) {
                numbers[number]++;
                total++;
            }
        }
    }
}

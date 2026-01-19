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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Builds a partial-information Game view from RemoteGameState for protocol bots.
 */
public final class ProtocolGameViewBuilder {
    private static final int MAX_NUMBER = 12;
    private static final int COPIES_PER_NUMBER = 12;
    private static final int TOTAL_WILDS = 18;
    private static final int DEFAULT_OPPONENT_HAND = 5;
    private static final Card[] NUMBER_POOL = new Card[MAX_NUMBER + 1];
    private static final Card WILD_CARD = new Card(-1, Card.CardColor.WILD);

    static {
        for (int i = 1; i <= MAX_NUMBER; i++) {
            NUMBER_POOL[i] = new Card(i, Card.CardColor.RED);
        }
    }

    private final String localPlayer;
    private final int[] realSeenNumbers = new int[MAX_NUMBER + 1];
    private int realSeenWild;
    private int realSeenTotal;

    public ProtocolGameViewBuilder(String localPlayer) {
        this.localPlayer = Objects.requireNonNull(localPlayer, "localPlayer");
    }

    public EnhancedFairView build(RemoteGameState state) {
        Board board = new Board(new DrawPile());
        populateBuildPiles(board, state.getBuildPiles());

        updateTalliesFromRemoteState(state);
        List<Card> unknownPool = buildUnknownPoolFromTallies();

        List<String> players = state.getPlayers();
        List<Player> viewPlayers = new ArrayList<>();
        Map<String, Integer> scores = new HashMap<>();
        Player self = null;

        for (String name : players) {
            ViewPlayer view = new ViewPlayer(name);
            boolean isSelf = name.equals(localPlayer);
            if (isSelf) {
                copyHand(state.getHand(), view.getHand());
            } else {
                fillUnknownHand(view.getHand(), DEFAULT_OPPONENT_HAND, unknownPool);
            }
            copyDiscards(state.getDiscardStacks(name), view);
            copyStock(state.getPlayerView(name), view, unknownPool);
            Integer score = state.getScore(name);
            scores.put(name, score == null ? 0 : score);
            viewPlayers.add(view);
            if (isSelf) {
                self = view;
            }
        }

        board.replaceDrawPile(unknownPool);
        int currentIndex = resolveCurrentIndex(state, players);
        Game viewGame = Game.createSimulation(viewPlayers, board, currentIndex, scores);
        return new EnhancedFairView(
                viewGame,
                self,
                Arrays.copyOf(realSeenNumbers, realSeenNumbers.length),
                realSeenWild,
                realSeenTotal
        );
    }

    private int resolveCurrentIndex(RemoteGameState state, List<String> players) {
        String current = state.getCurrentTurn();
        if (current == null) {
            return 0;
        }
        int idx = players.indexOf(current);
        return idx >= 0 ? idx : 0;
    }

    private void populateBuildPiles(Board board, RemoteGameState.BuildPileView[] piles) {
        for (int i = 0; i < piles.length; i++) {
            int size = Math.max(0, piles[i].size);
            for (int value = 1; value <= size; value++) {
                board.putCard(i, NUMBER_POOL[value]);
            }
        }
    }

    private void copyHand(List<String> cards, Hand hand) {
        hand.clear();
        for (String token : cards) {
            Card card = parseCardToken(token);
            if (card != null) {
                hand.draw(card);
            }
        }
    }

    private void fillUnknownHand(Hand hand, int count, List<Card> pool) {
        hand.clear();
        for (int i = 0; i < count; i++) {
            hand.draw(drawUnknown(pool));
        }
    }

    private void copyDiscards(List<List<String>> stacks, ViewPlayer player) {
        for (int i = 0; i < player.SIZE; i++) {
            DiscardPile pile = player.getDiscardPile(i + 1);
            pile.clear();
            if (i >= stacks.size()) {
                continue;
            }
            List<String> stack = stacks.get(i);
            for (int idx = stack.size() - 1; idx >= 0; idx--) {
                Card card = parseCardToken(stack.get(idx));
                if (card != null) {
                    pile.discard(card);
                }
            }
        }
    }

    private void copyStock(RemoteGameState.PlayerView view, ViewPlayer player, List<Card> pool) {
        StockPile stock = player.getStockPile();
        stock.clear();
        if (view == null) {
            return;
        }
        Integer size = view.stockCount;
        int total = size == null ? 0 : size;
        if (total <= 0) {
            return;
        }
        int hidden = Math.max(0, total - 1);
        for (int i = 0; i < hidden; i++) {
            stock.draw(drawUnknown(pool));
        }
        Card top = parseCardToken(view.stockTop);
        if (top != null) {
            stock.draw(top);
        }
    }

    private Card drawUnknown(List<Card> pool) {
        if (!pool.isEmpty()) {
            return pool.remove(pool.size() - 1);
        }
        return WILD_CARD;
    }

    private Card parseCardToken(String token) {
        if (token == null) {
            return null;
        }
        String trimmed = token.trim().toUpperCase(Locale.ROOT);
        if (trimmed.isEmpty() || trimmed.equals("X")) {
            return null;
        }
        if (trimmed.startsWith("SB")) {
            return WILD_CARD;
        }
        try {
            int value = Integer.parseInt(trimmed);
            if (value < 1 || value > MAX_NUMBER) {
                return null;
            }
            return NUMBER_POOL[value];
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void updateTalliesFromRemoteState(RemoteGameState state) {
        Arrays.fill(realSeenNumbers, 0);
        realSeenWild = 0;
        realSeenTotal = 0;

        RemoteGameState.BuildPileView[] piles = state.getBuildPiles();
        for (RemoteGameState.BuildPileView pile : piles) {
            recordBuildPile(pile);
        }

        for (String name : state.getPlayers()) {
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            if (view != null) {
                recordToken(view.stockTop);
            }
            for (List<String> stack : state.getDiscardStacks(name)) {
                for (String token : stack) {
                    recordToken(token);
                }
            }
        }

        for (String token : state.getHand()) {
            recordToken(token);
        }
    }

    private void recordBuildPile(RemoteGameState.BuildPileView pile) {
        if (pile == null) {
            return;
        }
        int size = Math.max(0, pile.size);
        if (size <= 0) {
            return;
        }
        boolean topWild = pile.topToken != null
                && pile.topToken.trim().toUpperCase(Locale.ROOT).startsWith("SB");
        if (topWild) {
            realSeenWild++;
            realSeenTotal++;
            size = Math.max(0, size - 1);
        }
        for (int value = 1; value <= size; value++) {
            realSeenNumbers[value]++;
            realSeenTotal++;
        }
    }

    private void recordToken(String token) {
        if (token == null) {
            return;
        }
        String trimmed = token.trim().toUpperCase(Locale.ROOT);
        if (trimmed.isEmpty() || trimmed.equals("X")) {
            return;
        }
        if (trimmed.startsWith("SB")) {
            realSeenWild++;
            realSeenTotal++;
            return;
        }
        try {
            int value = Integer.parseInt(trimmed);
            if (value >= 1 && value <= MAX_NUMBER) {
                realSeenNumbers[value]++;
                realSeenTotal++;
            }
        } catch (NumberFormatException ignored) {
            // Ignore bad tokens.
        }
    }

    private List<Card> buildUnknownPoolFromTallies() {
        int[] remainingNumbers = new int[MAX_NUMBER + 1];
        Arrays.fill(remainingNumbers, COPIES_PER_NUMBER);
        int remainingWild = TOTAL_WILDS;

        for (int value = 1; value <= MAX_NUMBER; value++) {
            remainingNumbers[value] = Math.max(0, remainingNumbers[value] - realSeenNumbers[value]);
        }
        remainingWild = Math.max(0, remainingWild - realSeenWild);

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

    private static final class ViewPlayer extends Player {
        private ViewPlayer(String name) {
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

        void recordToken(String token) {
            if (token == null) {
                return;
            }
            String trimmed = token.trim().toUpperCase(Locale.ROOT);
            if (trimmed.isEmpty() || trimmed.equals("X")) {
                return;
            }
            if (trimmed.startsWith("SB")) {
                wild++;
                total++;
                return;
            }
            try {
                int value = Integer.parseInt(trimmed);
                if (value >= 1 && value <= MAX_NUMBER) {
                    numbers[value]++;
                    total++;
                }
            } catch (NumberFormatException ignored) {
                // Ignore bad tokens.
            }
        }

        void recordNumber(int value) {
            if (value >= 1 && value <= MAX_NUMBER) {
                numbers[value]++;
                total++;
            }
        }
    }
}

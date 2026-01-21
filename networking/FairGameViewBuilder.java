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
 * Builds protocol-fair game views for both server-side and client-side bots.
 */
public final class FairGameViewBuilder {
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

    public EnhancedFairView buildFromGame(Game game, String playerName) {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(playerName, "playerName");

        Board board = new Board(new DrawPile());
        populateBuildPilesFromGame(game, board);

        SeenTally tally = tallyVisibleFromGame(game, playerName);
        List<Card> unknownPool = buildUnknownPool(tally);

        List<Player> viewPlayers = new ArrayList<>();
        Map<String, Integer> scores = new HashMap<>();
        Player self = null;
        for (Player original : game.getPlayers()) {
            ViewPlayer view = new ViewPlayer(original.getName());
            scores.put(original.getName(), game.getScore(original));
            boolean isSelf = original.getName().equals(playerName);
            copyDiscardsFromGame(original, view);
            copyHandFromGame(original, view, isSelf, unknownPool);
            copyStockFromGame(original, view, unknownPool);
            viewPlayers.add(view);
            if (isSelf) {
                self = view;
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
                viewPlayers,
                board,
                game.getCurrentPlayerIndex(),
                scores
        );
        return new EnhancedFairView(
                fairGame,
                self,
                Arrays.copyOf(tally.numbers, tally.numbers.length),
                tally.wild,
                tally.total
        );
    }

    public EnhancedFairView buildFromRemoteState(RemoteGameState state, String localPlayer) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(localPlayer, "localPlayer");

        Board board = new Board(new DrawPile());
        populateBuildPilesFromRemote(board, state.getBuildPiles());

        SeenTally tally = tallyVisibleFromRemote(state, localPlayer);
        List<Card> unknownPool = buildUnknownPool(tally);

        List<String> players = state.getPlayers();
        List<Player> viewPlayers = new ArrayList<>();
        Map<String, Integer> scores = new HashMap<>();
        Player self = null;

        for (String name : players) {
            ViewPlayer view = new ViewPlayer(name);
            boolean isSelf = name.equals(localPlayer);
            if (isSelf) {
                copyHandFromTokens(state.getHand(), view.getHand());
            } else {
                fillUnknownHand(view.getHand(), DEFAULT_OPPONENT_HAND, unknownPool);
            }
            copyDiscardsFromStacks(state.getDiscardStacks(name), view);
            copyStockFromRemote(state.getPlayerView(name), view, unknownPool);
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
                Arrays.copyOf(tally.numbers, tally.numbers.length),
                tally.wild,
                tally.total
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

    private void populateBuildPilesFromGame(Game game, Board board) {
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            BuildPile source = game.getBuildPile(i);
            int size = source.size();
            for (int value = 1; value <= size; value++) {
                board.putCard(i, NUMBER_POOL[value]);
            }
        }
    }

    private void populateBuildPilesFromRemote(Board board, RemoteGameState.BuildPileView[] piles) {
        for (int i = 0; i < piles.length; i++) {
            int size = Math.max(0, piles[i].size);
            for (int value = 1; value <= size; value++) {
                board.putCard(i, NUMBER_POOL[value]);
            }
        }
    }

    private SeenTally tallyVisibleFromGame(Game game, String playerName) {
        SeenTally tally = new SeenTally();
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            for (Card card : game.getBuildPile(i).getPile()) {
                tally.recordCard(card);
            }
        }
        for (Player player : game.getPlayers()) {
            for (int d = 1; d <= player.SIZE; d++) {
                for (Card card : player.getDiscardPile(d).getPile()) {
                    tally.recordCard(card);
                }
            }
            tally.recordCard(player.getStockPile().peekTopCard());
        }
        for (Player player : game.getPlayers()) {
            if (player.getName().equals(playerName)) {
                for (Card card : player.getHand().getPile()) {
                    tally.recordCard(card);
                }
                break;
            }
        }
        return tally;
    }

    private SeenTally tallyVisibleFromRemote(RemoteGameState state, String localPlayer) {
        SeenTally tally = new SeenTally();

        for (RemoteGameState.BuildPileView pile : state.getBuildPiles()) {
            recordBuildPile(tally, pile);
        }

        for (String name : state.getPlayers()) {
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            if (view != null) {
                tally.recordToken(view.stockTop);
            }
            for (List<String> stack : state.getDiscardStacks(name)) {
                for (String token : stack) {
                    tally.recordToken(token);
                }
            }
        }

        for (String token : state.getHand()) {
            tally.recordToken(token);
        }

        return tally;
    }

    private void recordBuildPile(SeenTally tally, RemoteGameState.BuildPileView pile) {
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
            tally.wild++;
            tally.total++;
            size = Math.max(0, size - 1);
        }
        for (int value = 1; value <= size; value++) {
            tally.numbers[value]++;
            tally.total++;
        }
    }

    private void copyDiscardsFromGame(Player original, ViewPlayer target) {
        for (int d = 1; d <= original.SIZE; d++) {
            DiscardPile dst = target.getDiscardPile(d);
            dst.clear();
            DiscardPile src = original.getDiscardPile(d);
            for (Card card : src.getPile()) {
                dst.discard(copyCard(card));
            }
        }
    }

    private void copyDiscardsFromStacks(List<List<String>> stacks, ViewPlayer player) {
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

    private void copyHandFromGame(Player original, ViewPlayer target, boolean isSelf, List<Card> pool) {
        Hand hand = target.getHand();
        hand.clear();
        if (isSelf) {
            for (Card card : original.getHand().getPile()) {
                hand.draw(copyCard(card));
            }
            return;
        }
        int count = original.getHand().size();
        for (int i = 0; i < count; i++) {
            hand.draw(drawUnknown(pool));
        }
    }

    private void copyHandFromTokens(List<String> cards, Hand hand) {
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

    private void copyStockFromGame(Player original, ViewPlayer target, List<Card> pool) {
        StockPile stock = target.getStockPile();
        stock.clear();
        int size = original.getStockPile().size();
        if (size <= 0) {
            return;
        }
        int hidden = Math.max(0, size - 1);
        for (int i = 0; i < hidden; i++) {
            stock.draw(drawUnknown(pool));
        }
        Card top = original.getStockPile().peekTopCard();
        stock.draw(copyCard(top));
    }

    private void copyStockFromRemote(RemoteGameState.PlayerView view, ViewPlayer player, List<Card> pool) {
        StockPile stock = player.getStockPile();
        stock.clear();
        if (view == null) {
            return;
        }
        Integer size = view.stockCount;
        int hidden = size == null || size <= 0 ? 0 : Math.max(0, size - 1);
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
        protocol.ProtocolCodec.CardToken parsed = protocol.ProtocolCodec.parseCardToken(token, false);
        if (parsed == null) {
            return null;
        }
        if (parsed.skipBo) {
            return WILD_CARD;
        }
        if (parsed.number == null || parsed.number < 1 || parsed.number > MAX_NUMBER) {
            return null;
        }
        return NUMBER_POOL[parsed.number];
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

    private List<Card> buildUnknownPool(SeenTally tally) {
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

    private static final class ViewPlayer extends Player {
        private ViewPlayer(String name) {
            super(name, new Hand(), new StockPile());
        }

        @Override
        public Local.Model.Moves.Moves determineMove(Game game) {
            return null;
        }
    }

    private static final class SeenTally {
        final int[] numbers = new int[MAX_NUMBER + 1];
        int wild;
        int total;

        void recordCard(Card card) {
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
    }
}

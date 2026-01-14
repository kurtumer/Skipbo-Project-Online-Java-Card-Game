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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

public class SmartStrategy implements Strategy {
    private static final String NAME = "Smart";
    private static final int MAX_NUMBER = 12;
    private static final int COPIES_PER_NUMBER = 12;
    private static final int TOTAL_WILDS = 18;
    private static final int TOTAL_CARDS = COPIES_PER_NUMBER * MAX_NUMBER + TOTAL_WILDS;
    private static final double TERMINAL_SCORE = 5000.0;
    private static final long ROLLOUT_BUDGET_MS =
            readLongProperty("skipbo.rollout.ms", 3000L);
    private static final int MAX_ROLLOUTS =
            readIntProperty("skipbo.rollout.max", 2500);
    private static final int ROLLOUT_PLIES =
            readIntProperty("skipbo.rollout.plies", 40);
    private static final double ROLLOUT_SCORE_WEIGHT = 0.2;
    private static final double UCB_EXPLORATION = 1.4;
    private static final Strategy ROLLOUT_STRATEGY = new HeuristicRolloutStrategy();
    private static final int ROLLOUT_THREADS = Math.max(1, readIntProperty(
            "skipbo.rollout.threads",
            Math.max(1, Runtime.getRuntime().availableProcessors())
    ));
    private static final ExecutorService ROLLOUT_POOL = Executors.newFixedThreadPool(
            ROLLOUT_THREADS, new DaemonThreadFactory("smart-rollout"));

    private final Set<Card> seenCards = new HashSet<>();
    private final int[] seenNumbers = new int[MAX_NUMBER + 1];
    private int seenWild;
    private Board lastObservedBoard;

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
            List<MoveCandidate> decisionCandidates = preferStockCandidates(candidates);
            Moves monteCarlo = pickMonteCarloMove(game, player, decisionCandidates);
            return monteCarlo != null ? monteCarlo : pickBestCandidate(decisionCandidates);
        }

        return chooseDiscardMove(game, player);
    }

    private Moves pickMonteCarloMove(Game game, Player player, List<MoveCandidate> candidates) {
        if (candidates.size() <= 1) {
            return null;
        }
        int selfIndex = game.getPlayers().indexOf(player);
        if (selfIndex < 0) {
            return null;
        }
        RolloutConfig config = rolloutConfig(game);
        if (!config.enabled()) {
            return null;
        }

        DoubleAdder[] totals = new DoubleAdder[candidates.size()];
        LongAdder[] visits = new LongAdder[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            totals[i] = new DoubleAdder();
            visits[i] = new LongAdder();
        }
        long deadline = System.nanoTime() + config.budgetMs * 1_000_000L;
        AtomicInteger totalRollouts = new AtomicInteger();
        int threads = Math.max(1, Math.min(ROLLOUT_THREADS, config.maxRollouts));
        List<Future<?>> futures = new ArrayList<>(threads);
        for (int i = 0; i < threads; i++) {
            futures.add(ROLLOUT_POOL.submit(() ->
                    runRolloutLoop(game, selfIndex, candidates, totals, visits, totalRollouts, deadline, config)));
        }
        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (ExecutionException ignored) {
                // Ignore rollout failures; fall back to heuristic scoring.
            }
        }

        if (totalRollouts.get() == 0) {
            return null;
        }

        double bestScore = Double.NEGATIVE_INFINITY;
        int bestIndex = -1;
        for (int i = 0; i < candidates.size(); i++) {
            long count = visits[i].sum();
            double avg = count > 0 ? totals[i].sum() / count : 0.0;
            double combined = candidates.get(i).score + avg * config.scoreWeight;
            if (combined > bestScore) {
                bestScore = combined;
                bestIndex = i;
            }
        }

        if (bestIndex < 0) {
            return null;
        }
        return candidates.get(bestIndex).move;
    }

    private void runRolloutLoop(Game game, int selfIndex, List<MoveCandidate> candidates,
                                DoubleAdder[] totals, LongAdder[] visits, AtomicInteger totalRollouts,
                                long deadline, RolloutConfig config) {
        Random rng = new Random(System.nanoTime() ^ Thread.currentThread().getId());
        while (System.nanoTime() < deadline) {
            int attempt = totalRollouts.getAndIncrement();
            if (attempt >= config.maxRollouts) {
                break;
            }
            int candidateIndex = selectCandidateIndex(totals, visits, attempt, rng);
            double value = rolloutCandidate(game, selfIndex, candidates.get(candidateIndex).move, rng, config.plies);
            totals[candidateIndex].add(value);
            visits[candidateIndex].increment();
        }
    }

    private int selectCandidateIndex(DoubleAdder[] totals, LongAdder[] visits, int totalVisits, Random rng) {
        int n = visits.length;
        for (int i = 0; i < n; i++) {
            if (visits[i].sum() == 0L) {
                return i;
            }
        }
        double logTotal = Math.log(totalVisits + 1.0);
        double best = Double.NEGATIVE_INFINITY;
        int bestIndex = rng.nextInt(n);
        for (int i = 0; i < n; i++) {
            long count = visits[i].sum();
            if (count <= 0) {
                return i;
            }
            double avg = totals[i].sum() / count;
            double ucb = avg + UCB_EXPLORATION * Math.sqrt(logTotal / count);
            if (ucb > best) {
                best = ucb;
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    private double rolloutCandidate(Game game, int selfIndex, Moves firstMove, Random rng, int maxPlies) {
        Game sim = determinizeGame(game, selfIndex, rng);
        if (sim == null) {
            return Double.NEGATIVE_INFINITY;
        }
        Player simSelf = sim.getPlayers().get(selfIndex);

        Game.MoveResult result = sim.applyMove(firstMove, simSelf);
        if (!result.isApplied()) {
            if (result.isEndTurn()) {
                sim.refillHand(simSelf);
                sim.advanceTurn();
            } else {
                return Double.NEGATIVE_INFINITY;
            }
        } else {
            if (sim.gameOver()) {
                return evaluateState(sim, simSelf);
            }
            if (result.isEndTurn()) {
                sim.refillHand(simSelf);
                sim.advanceTurn();
            } else if (simSelf.getHand().isEmpty()) {
                sim.refillHand(simSelf);
            }
        }

        int plies = 0;
        while (plies < maxPlies && !sim.gameOver()) {
            Player current = sim.getCurrentPlayer();
            Moves move = ROLLOUT_STRATEGY.determineMove(sim, current);
            Game.MoveResult res = sim.applyMove(move, current);
            if (!res.isApplied()) {
                if (res.isEndTurn()) {
                    sim.refillHand(current);
                    sim.advanceTurn();
                } else {
                    sim.advanceTurn();
                }
                plies++;
                continue;
            }

            if (sim.gameOver()) {
                break;
            }
            if (res.isEndTurn()) {
                sim.refillHand(current);
                sim.advanceTurn();
            } else if (current.getHand().isEmpty()) {
                sim.refillHand(current);
            }
            plies++;
        }

        return evaluateState(sim, simSelf);
    }

    private Game determinizeGame(Game game, int selfIndex, Random rng) {
        Board boardCopy = game.getBoard().deepCopy();
        List<Player> originalPlayers = game.getPlayers();
        List<Card> pool = buildUnknownPool(game, selfIndex, rng);

        List<Player> simPlayers = new ArrayList<>(originalPlayers.size());
        for (int i = 0; i < originalPlayers.size(); i++) {
            Player original = originalPlayers.get(i);
            SimPlayer sim = new SimPlayer(original.getName());
            simPlayers.add(sim);

            for (int d = 1; d <= original.SIZE; d++) {
                copyPile(original.getDiscardPile(d), sim.getDiscardPile(d));
            }

            if (i == selfIndex) {
                copyPile(original.getHand(), sim.getHand());
            } else {
                fillFromPool(sim.getHand(), pool, original.getHand().size());
            }

            fillStockFromPool(sim.getStockPile(), original.getStockPile(), pool);
        }

        // Use only public info plus our hand; unknown cards are randomized into the hidden zones.
        List<Card> drawPile = boardCopy.getDrawPile();
        drawPile.clear();
        while (!pool.isEmpty()) {
            drawPile.add(pool.remove(pool.size() - 1));
        }

        return Game.createSimulation(simPlayers, boardCopy, game.getCurrentPlayerIndex());
    }

    private List<Card> buildUnknownPool(Game game, int selfIndex, Random rng) {
        int[] remainingNumbers = new int[MAX_NUMBER + 1];
        Arrays.fill(remainingNumbers, COPIES_PER_NUMBER);
        int remainingWild = TOTAL_WILDS;

        Board board = game.getBoard();
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            for (Card card : board.getBuildPile(i).getPile()) {
                remainingWild = decrementRemaining(card, remainingNumbers, remainingWild);
            }
        }
        for (Card card : board.getCompletedPile()) {
            remainingWild = decrementRemaining(card, remainingNumbers, remainingWild);
        }

        List<Player> players = game.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            for (int d = 1; d <= p.SIZE; d++) {
                for (Card card : p.getDiscardPile(d).getPile()) {
                    remainingWild = decrementRemaining(card, remainingNumbers, remainingWild);
                }
            }
            Card stockTop = p.getStockPile().peekTopCard();
            remainingWild = decrementRemaining(stockTop, remainingNumbers, remainingWild);
            if (i == selfIndex) {
                for (Card card : p.getHand().getPile()) {
                    remainingWild = decrementRemaining(card, remainingNumbers, remainingWild);
                }
            }
        }

        List<Card> pool = new ArrayList<>();
        for (int value = 1; value <= MAX_NUMBER; value++) {
            int count = remainingNumbers[value];
            for (int i = 0; i < count; i++) {
                pool.add(new Card(value, Card.CardColor.RED));
            }
        }
        for (int i = 0; i < remainingWild; i++) {
            pool.add(new Card(-1, Card.CardColor.WILD));
        }
        Collections.shuffle(pool, rng);
        return pool;
    }

    private int decrementRemaining(Card card, int[] remainingNumbers, int remainingWild) {
        if (card == null) {
            return remainingWild;
        }
        if (card.isWild()) {
            return remainingWild > 0 ? remainingWild - 1 : 0;
        }
        int number = card.getCardNumber();
        if (number >= 1 && number <= MAX_NUMBER && remainingNumbers[number] > 0) {
            remainingNumbers[number]--;
        }
        return remainingWild;
    }

    private void copyPile(DiscardPile source, DiscardPile target) {
        target.clear();
        for (Card card : source.getPile()) {
            target.draw(copyCard(card));
        }
    }

    private void copyPile(Hand source, Hand target) {
        target.clear();
        for (Card card : source.getPile()) {
            target.draw(copyCard(card));
        }
    }

    private void fillFromPool(Hand target, List<Card> pool, int count) {
        target.clear();
        for (int i = 0; i < count; i++) {
            Card card = drawFromPool(pool);
            if (card == null) {
                break;
            }
            target.draw(card);
        }
    }

    private void fillStockFromPool(Local.Model.piles.StockPile target, Local.Model.piles.StockPile source,
                                   List<Card> pool) {
        target.clear();
        int size = source.size();
        if (size <= 0) {
            return;
        }
        int hiddenCount = Math.max(0, size - 1);
        for (int i = 0; i < hiddenCount; i++) {
            Card card = drawFromPool(pool);
            if (card == null) {
                break;
            }
            target.draw(card);
        }
        Card top = source.peekTopCard();
        if (top != null) {
            target.draw(copyCard(top));
        }
    }

    private Card drawFromPool(List<Card> pool) {
        if (!pool.isEmpty()) {
            return pool.remove(pool.size() - 1);
        }
        return null;
    }

    private Card copyCard(Card card) {
        if (card == null) {
            return null;
        }
        return new Card(card.getCardNumber(), card.getCardColor());
    }

    private double evaluateState(Game game, Player self) {
        if (game.gameOver()) {
            return game.getCurrentPlayer() == self ? TERMINAL_SCORE : -TERMINAL_SCORE;
        }
        Board board = game.getBoard();
        int[] expected = expectedNextValues(board);
        int selfStock = self.getStockPile().size();
        int opponentCount = 0;
        int minOpponentStock = Integer.MAX_VALUE;
        int totalOpponentStock = 0;
        int opponentPlayableStock = 0;
        int opponentLowStockPressure = 0;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            int stock = player.getStockPile().size();
            totalOpponentStock += stock;
            minOpponentStock = Math.min(minOpponentStock, stock);
            int pressure = Math.max(0, 6 - stock);
            opponentLowStockPressure += pressure * pressure;
            if (canPlaceOnAnyBuild(player.getStockPile().peekTopCard(), expected)) {
                opponentPlayableStock++;
            }
            opponentCount++;
        }
        if (opponentCount == 0) {
            minOpponentStock = 0;
        }
        double avgOpponentStock = opponentCount > 0 ? (double) totalOpponentStock / opponentCount : 0.0;
        int buildProgress = 0;
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            buildProgress += board.getBuildPile(i).size();
        }
        int playable = countPlayableCards(self, board);
        int wilds = countWilds(self.getHand());
        double buildWeight = opponentCount <= 1 ? 2.0 : (opponentCount == 2 ? 1.0 : 0.5);
        double value = (minOpponentStock - selfStock) * 140.0
                + (avgOpponentStock - selfStock) * 30.0
                + buildProgress * buildWeight
                + playable * 22.0
                + wilds * 15.0
                - opponentPlayableStock * 180.0
                - opponentLowStockPressure * 45.0;
        return clamp(value, -TERMINAL_SCORE, TERMINAL_SCORE);
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private int countPlayableCards(Player player, Board board) {
        int[] expected = expectedNextValues(board);
        int count = 0;
        Card stockTop = player.getStockPile().peekTopCard();
        if (canPlaceOnAnyBuild(stockTop, expected)) {
            count++;
        }
        Hand hand = player.getHand();
        for (int i = 1; i <= hand.size(); i++) {
            if (canPlaceOnAnyBuild(hand.getCard(i), expected)) {
                count++;
            }
        }
        for (int d = 1; d <= player.SIZE; d++) {
            if (canPlaceOnAnyBuild(player.getDiscardPile(d).peekTopCard(), expected)) {
                count++;
            }
        }
        return count;
    }

    private int countWilds(Hand hand) {
        int count = 0;
        for (Card card : hand.getPile()) {
            if (card != null && card.isWild()) {
                count++;
            }
        }
        return count;
    }

    private static double rolloutContinuationScore(RolloutCounts counts, int expectedValue) {
        if (expectedValue < 1 || expectedValue > MAX_NUMBER) {
            return 0.0;
        }
        int remaining = counts.remainingOf(expectedValue) + counts.wilds;
        if (counts.total <= 0) {
            return 0.0;
        }
        return (100.0 * remaining) / counts.total;
    }

    private static double rolloutUsefulnessScore(Card card, int[] expected, RolloutCounts counts) {
        if (card == null) {
            return -1000.0;
        }
        if (card.isWild()) {
            return 1000.0;
        }
        int value = card.getCardNumber();
        int minDistance = Integer.MAX_VALUE;
        for (int exp : expected) {
            int diff = value - exp;
            int distance = diff >= 0 ? diff : (MAX_NUMBER - exp + value + 1);
            minDistance = Math.min(minDistance, distance);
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
        score -= counts.remainingOf(value) * 2.0;
        return score;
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

    private static int estimateNextMoveCount(Game game, Player player, int buildIndexPlayed, boolean usedStock,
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

    private static boolean canPlaceOnAnyBuild(Card card, int[] expected) {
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

    private static double blockOpponentScore(Game game, Player self, int expectedBefore, int expectedAfter) {
        double score = 0.0;
        if (expectedBefore >= 1 && expectedBefore <= MAX_NUMBER) {
            score += 40.0 * countOpponentsNeeding(game, self, expectedBefore);
        }
        if (expectedAfter >= 1 && expectedAfter <= MAX_NUMBER) {
            score -= 20.0 * countOpponentsNeeding(game, self, expectedAfter);
        }
        return score;
    }

    private static double countOpponentsNeeding(Game game, Player self, int value) {
        double count = 0.0;
        for (Player p : game.getPlayers()) {
            if (p == self) {
                continue;
            }
            int stockSize = p.getStockPile().size();
            double pressure = 1.0 + Math.max(0, 6 - stockSize) * 0.35;
            Card stockTop = p.getStockPile().peekTopCard();
            if (matchesValue(stockTop, value)) {
                count += 1.5 * pressure;
            }
            for (int d = 1; d <= p.SIZE; d++) {
                Card top = p.getDiscardPile(d).peekTopCard();
                if (matchesValue(top, value)) {
                    count += pressure;
                }
            }
        }
        return count;
    }

    private static boolean matchesValue(Card card, int value) {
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
            int diff = value - exp;
            int distance = diff >= 0 ? diff : (MAX_NUMBER - exp + value + 1);
            minDistance = Math.min(minDistance, distance);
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

    private static int[] expectedNextValues(Board board) {
        int[] expected = new int[Board.BUILD_PILE_COUNT];
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            expected[i] = board.getBuildPile(i).expectedNextValue();
            if (expected[i] > MAX_NUMBER) {
                expected[i] = 1;
            }
        }
        return expected;
    }

    private static int nextExpected(int currentExpected) {
        int next = currentExpected + 1;
        return next > MAX_NUMBER ? 1 : next;
    }

    private List<MoveCandidate> preferStockCandidates(List<MoveCandidate> candidates) {
        boolean hasStock = false;
        for (MoveCandidate candidate : candidates) {
            if (candidate.move instanceof StockMoves) {
                hasStock = true;
                break;
            }
        }
        if (!hasStock) {
            return candidates;
        }
        List<MoveCandidate> filtered = new ArrayList<>();
        for (MoveCandidate candidate : candidates) {
            if (candidate.move instanceof StockMoves) {
                filtered.add(candidate);
            }
        }
        return filtered;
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
        if (board != lastObservedBoard || isFreshRound(game, board)) {
            resetSeenState(board);
        }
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
    }

    private void resetSeenState(Board board) {
        seenCards.clear();
        Arrays.fill(seenNumbers, 0);
        seenWild = 0;
        lastObservedBoard = board;
    }

    private boolean isFreshRound(Game game, Board board) {
        int initialStock = initialStockSize(game);
        if (board.getCompletedPileSize() != 0) {
            return false;
        }
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            if (board.getBuildPile(i).size() != 0) {
                return false;
            }
        }
        for (Player player : game.getPlayers()) {
            if (player.getStockPile().size() != initialStock) {
                return false;
            }
            for (int d = 1; d <= player.SIZE; d++) {
                if (player.getDiscardPile(d).size() != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private int initialStockSize(Game game) {
        return game.getPlayers().size() <= 4 ? 30 : 20;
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

    private RolloutConfig rolloutConfig(Game game) {
        if (ROLLOUT_BUDGET_MS <= 0 || MAX_ROLLOUTS <= 0 || ROLLOUT_PLIES <= 0) {
            return RolloutConfig.disabled();
        }
        int playerCount = Math.max(2, game.getPlayers().size());
        int extraPlayers = Math.max(0, playerCount - 2);
        double scale = 1.0 + (extraPlayers * 0.5);
        long budget = Math.round(ROLLOUT_BUDGET_MS * scale);
        int maxRollouts = (int) Math.round(MAX_ROLLOUTS * scale);
        int plies = ROLLOUT_PLIES + extraPlayers * 8;
        double scoreWeight = ROLLOUT_SCORE_WEIGHT * (1.0 + extraPlayers * 0.15);
        budget = Math.max(1L, budget);
        maxRollouts = Math.max(1, maxRollouts);
        plies = Math.max(1, plies);
        scoreWeight = Math.min(0.6, Math.max(0.05, scoreWeight));
        return new RolloutConfig(budget, maxRollouts, plies, scoreWeight);
    }

    private static final class RolloutConfig {
        private final long budgetMs;
        private final int maxRollouts;
        private final int plies;
        private final double scoreWeight;

        private RolloutConfig(long budgetMs, int maxRollouts, int plies, double scoreWeight) {
            this.budgetMs = budgetMs;
            this.maxRollouts = maxRollouts;
            this.plies = plies;
            this.scoreWeight = scoreWeight;
        }

        private static RolloutConfig disabled() {
            return new RolloutConfig(0L, 0, 0, 0.0);
        }

        private boolean enabled() {
            return budgetMs > 0 && maxRollouts > 0 && plies > 0;
        }
    }

    private static final class RolloutCounts {
        private final int[] numberCounts;
        private final int wilds;
        private final int total;

        private RolloutCounts(int[] numberCounts, int wilds, int total) {
            this.numberCounts = numberCounts;
            this.wilds = wilds;
            this.total = total;
        }

        private static RolloutCounts fromBoard(Board board) {
            int[] counts = new int[MAX_NUMBER + 1];
            int wilds = 0;
            int total = 0;
            for (Card card : board.getDrawPile()) {
                if (card == null) {
                    continue;
                }
                total++;
                if (card.isWild()) {
                    wilds++;
                } else {
                    int value = card.getCardNumber();
                    if (value >= 1 && value <= MAX_NUMBER) {
                        counts[value]++;
                    }
                }
            }
            for (Card card : board.getCompletedPile()) {
                if (card == null) {
                    continue;
                }
                total++;
                if (card.isWild()) {
                    wilds++;
                } else {
                    int value = card.getCardNumber();
                    if (value >= 1 && value <= MAX_NUMBER) {
                        counts[value]++;
                    }
                }
            }
            return new RolloutCounts(counts, wilds, total);
        }

        private int remainingOf(int value) {
            if (value < 1 || value > MAX_NUMBER) {
                return 0;
            }
            return numberCounts[value];
        }
    }

    private static final class HeuristicRolloutStrategy implements Strategy {
        @Override
        public String getName() {
            return "HeuristicRollout";
        }

        @Override
        public Moves determineMove(Game game, Player player) {
            Board board = game.getBoard();
            int[] expected = expectedNextValues(board);
            RolloutCounts counts = RolloutCounts.fromBoard(board);

            MoveCandidate best = null;

            Card stockTop = player.getStockPile().peekTopCard();
            if (stockTop != null) {
                for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
                    BuildPile bp = board.getBuildPile(b);
                    if (!bp.canPlaceCard(stockTop)) {
                        continue;
                    }
                    int expectedAfter = nextExpected(expected[b]);
                    double score = 1000.0;
                    if (player.getStockPile().size() == 1) {
                        score += 8000.0;
                    }
                    score += rolloutContinuationScore(counts, expectedAfter);
                    score += blockOpponentScore(game, player, expected[b], expectedAfter);
                    score += 15.0 * estimateNextMoveCount(game, player, b, true, -1, -1);
                    best = pickBetter(best, new StockMoves('s', b), score);
                }
            }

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
                    score += rolloutContinuationScore(counts, expectedAfter);
                    score += blockOpponentScore(game, player, expected[b], expectedAfter);
                    score += 12.0 * estimateNextMoveCount(game, player, b, false, -1, d);
                    best = pickBetter(best, new CardMoves('d', d, 'b', b), score);
                }
            }

            Hand hand = player.getHand();
            for (int h = 1; h <= hand.size(); h++) {
                Card card = hand.getCard(h);
                for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
                    BuildPile bp = board.getBuildPile(b);
                    if (!bp.canPlaceCard(card)) {
                        continue;
                    }
                    int expectedAfter = nextExpected(expected[b]);
                    double score = 400.0;
                    score += rolloutContinuationScore(counts, expectedAfter);
                    score += blockOpponentScore(game, player, expected[b], expectedAfter);
                    score += 10.0 * estimateNextMoveCount(game, player, b, false, h, -1);
                    if (card.isWild()) {
                        score -= 40.0;
                    }
                    best = pickBetter(best, new CardMoves('h', h, 'b', b), score);
                }
            }

            if (best != null) {
                return best.move;
            }

            return chooseDiscardMove(player, expected, counts);
        }

        private static MoveCandidate pickBetter(MoveCandidate best, Moves move, double score) {
            if (best == null || score > best.score) {
                return new MoveCandidate(move, score);
            }
            return best;
        }

        private static Moves chooseDiscardMove(Player player, int[] expected, RolloutCounts counts) {
            Hand hand = player.getHand();
            if (hand.isEmpty()) {
                return null;
            }
            double bestScore = Double.NEGATIVE_INFINITY;
            int bestHandIndex = 1;
            int bestDiscardIndex = 1;

            for (int h = 1; h <= hand.size(); h++) {
                Card card = hand.getCard(h);
                double usefulness = rolloutUsefulnessScore(card, expected, counts);

                for (int d = 1; d <= player.SIZE; d++) {
                    DiscardPile dp = player.getDiscardPile(d);
                    Card top = dp.peekTopCard();
                    double topUsefulness = top == null ? -1000.0 : rolloutUsefulnessScore(top, expected, counts);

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
    }

    private static final class SimPlayer extends Player {
        private SimPlayer(String name) {
            super(name, new Hand(), new Local.Model.piles.StockPile());
        }

        @Override
        public Moves determineMove(Game game) {
            return null;
        }
    }

    private static int readIntProperty(String key, int defaultValue) {
        String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return value > 0 ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static long readLongProperty(String key, long defaultValue) {
        String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return value > 0 ? value : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static final class DaemonThreadFactory implements ThreadFactory {
        private final String namePrefix;
        private final AtomicInteger counter = new AtomicInteger();

        private DaemonThreadFactory(String namePrefix) {
            this.namePrefix = namePrefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, namePrefix + "-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}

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

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ThreadLocalRandom;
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
            readLongProperty("skipbo.rollout.ms", 25000L);
    private static final int MAX_ROLLOUTS =
            readIntProperty("skipbo.rollout.max", 180000);
    private static final int ROLLOUT_PLIES =
            readIntProperty("skipbo.rollout.plies", 180);
    private static final double ROLLOUT_SCORE_WEIGHT = 0.32;
    private static final double UCB_EXPLORATION = 1.7;
    private static final Strategy ROLLOUT_STRATEGY = new HeuristicRolloutStrategy();
    private static final int ROLLOUT_THREADS = Math.max(1, readIntProperty(
            "skipbo.rollout.threads",
            Math.max(1, Runtime.getRuntime().availableProcessors())
    ));
    private static final boolean ROLLOUT_BENCH = Boolean.getBoolean("skipbo.rollout.bench");
    private static final boolean DEBUG = Boolean.getBoolean("skipbo.smart.debug");
    private static final ExecutorService ROLLOUT_POOL = Executors.newFixedThreadPool(
            ROLLOUT_THREADS, new DaemonThreadFactory("smart-rollout"));

    private final int[] seenNumbers = new int[MAX_NUMBER + 1];
    private int seenTotal;
    private int seenWild;
    private long rolloutBudgetOverrideMs = -1L;

    public static void shutdownRollouts() {
        ROLLOUT_POOL.shutdown();
        try {
            if (!ROLLOUT_POOL.awaitTermination(5, TimeUnit.SECONDS)) {
                ROLLOUT_POOL.shutdownNow();
            }
        } catch (InterruptedException e) {
            ROLLOUT_POOL.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Moves determineMove(Game game, Player player) {
        VisibleTally tally = tallyVisible(game, player);
        applySeenTallies(tally.numbers, tally.wild, tally.total);
        return determineMoveInternal(game, player);
    }

    public Moves determineMoveWithSeen(Game game, Player player, int[] numbers, int wild, int total) {
        applySeenTallies(numbers, wild, total);
        return determineMoveInternal(game, player);
    }

    public Moves determineMoveWithSeen(Game game, Player player, int[] numbers, int wild, int total,
                                       long rolloutBudgetMs) {
        applySeenTallies(numbers, wild, total);
        long previous = rolloutBudgetOverrideMs;
        rolloutBudgetOverrideMs = rolloutBudgetMs;
        try {
            return determineMoveInternal(game, player);
        } finally {
            rolloutBudgetOverrideMs = previous;
        }
    }

    private void applySeenTallies(int[] numbers, int wild, int total) {
        Arrays.fill(seenNumbers, 0);
        if (numbers != null) {
            System.arraycopy(numbers, 0, seenNumbers, 0, Math.min(numbers.length, seenNumbers.length));
        }
        seenWild = Math.max(0, wild);
        int computedTotal = seenWild;
        for (int value = 1; value < seenNumbers.length; value++) {
            computedTotal += Math.max(0, seenNumbers[value]);
        }
        seenTotal = total > 0 ? total : computedTotal;
    }

    private static void debug(String format, Object... args) {
        if (!DEBUG) {
            return;
        }
        String message = args == null || args.length == 0
                ? format
                : String.format(Locale.ROOT, format, args);
        System.out.println("[smart] " + message);
    }

    private static int effectivePlayerCount(Game game) {
        if (game == null) {
            return 3;
        }
        return Math.max(2, game.getPlayers().size());
    }

    private long rolloutBudgetMs() {
        return rolloutBudgetOverrideMs >= 0 ? rolloutBudgetOverrideMs : ROLLOUT_BUDGET_MS;
    }

    private Moves determineMoveInternal(Game game, Player player) {
        List<MoveCandidate> candidates = new ArrayList<>();
        Board board = game.getBoard();

        addStockMoves(game, player, board, candidates);
        addDiscardMoves(game, player, board, candidates);
        addHandMoves(game, player, board, candidates);

        debug("candidates=%d player=%s stock=%d hand=%d",
                candidates.size(),
                player.getName(),
                player.getStockPile().size(),
                player.getHand().size());

        if (!candidates.isEmpty()) {
            List<MoveCandidate> decisionCandidates = preferStockCandidates(candidates, game, player);
            decisionCandidates = topCandidates(decisionCandidates, candidateLimit(game));
            Moves monteCarlo = pickMonteCarloMove(game, player, decisionCandidates);
            return monteCarlo != null ? monteCarlo : pickBestCandidate(decisionCandidates);
        }

        Moves discard = chooseDiscardMove(game, player);
        debug("no build moves; discard=%s", discard);
        return discard;
    }

    private Moves pickMonteCarloMove(Game game, Player player, List<MoveCandidate> candidates) {
        if (candidates.size() <= 1) {
            return null;
        }
        int selfIndex = game.getPlayers().indexOf(player);
        if (selfIndex < 0) {
            return null;
        }
        RolloutConfig config = rolloutConfig(game, player);
        if (!config.enabled()) {
            return null;
        }

        int playerCount = effectivePlayerCount(game);
        double maxScore = Double.NEGATIVE_INFINITY;
        double secondScore = Double.NEGATIVE_INFINITY;
        double minScore = Double.POSITIVE_INFINITY;
        for (MoveCandidate candidate : candidates) {
            double score = candidate.score;
            if (score > maxScore) {
                secondScore = maxScore;
                maxScore = score;
            } else if (score > secondScore) {
                secondScore = score;
            }
            if (score < minScore) {
                minScore = score;
            }
        }
        double skipThreshold = 400.0 + (playerCount - 2) * 120.0;
        if (secondScore != Double.NEGATIVE_INFINITY && (maxScore - secondScore) > skipThreshold) {
            debug("skip rollouts: gap=%.1f threshold=%.1f", (maxScore - secondScore), skipThreshold);
            return null;
        }
        debug("rollout config: players=%d budget=%dms max=%d plies=%d weight=%.2f candidates=%d",
                playerCount,
                config.budgetMs,
                config.maxRollouts,
                config.plies,
                config.scoreWeight,
                candidates.size());
        double range = maxScore - minScore;
        double rolloutScale = Math.max(150.0, Math.min(900.0, range * 0.6));
        rolloutScale *= 1.0 + (playerCount - 2) * 0.08;
        rolloutScale = Math.min(1200.0, rolloutScale);

        DoubleAdder[] totals = new DoubleAdder[candidates.size()];
        DoubleAdder[] squares = new DoubleAdder[candidates.size()];
        LongAdder[] visits = new LongAdder[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            totals[i] = new DoubleAdder();
            squares[i] = new DoubleAdder();
            visits[i] = new LongAdder();
        }
        long deadline = System.nanoTime() + config.budgetMs * 1_000_000L;
        AtomicInteger totalRollouts = new AtomicInteger();
        int threads = Math.max(1, Math.min(ROLLOUT_THREADS, config.maxRollouts));
        double exploration = adaptiveUcb(game, player);
        List<Future<?>> futures = new ArrayList<>(threads);
        long benchStart = ROLLOUT_BENCH ? System.nanoTime() : 0L;
        for (int i = 0; i < threads; i++) {
            futures.add(ROLLOUT_POOL.submit(() ->
                    runRolloutLoop(game, selfIndex, candidates, totals, squares, visits,
                            totalRollouts, deadline, config, exploration)));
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
        if (ROLLOUT_BENCH) {
            long elapsed = System.nanoTime() - benchStart;
            long done = 0L;
            for (LongAdder visit : visits) {
                done += visit.sum();
            }
            double rps = elapsed > 0 ? (done * 1_000_000_000.0) / elapsed : 0.0;
            System.out.printf("SmartStrategy rollouts: %d in %.2f ms (%.0f/sec)%n",
                    done, elapsed / 1_000_000.0, rps);
        }

        if (totalRollouts.get() == 0) {
            return null;
        }

        double bestScore = Double.NEGATIVE_INFINITY;
        int bestIndex = -1;
        for (int i = 0; i < candidates.size(); i++) {
            long count = visits[i].sum();
            double avg = count > 0 ? totals[i].sum() / count : 0.0;
            double variance = 0.0;
            if (count > 1) {
                double meanSq = squares[i].sum() / count;
                variance = Math.max(0.0, meanSq - avg * avg);
            }
            double adjusted = riskAdjustedValue(avg, variance, game);
            double combined = candidates.get(i).score + adjusted * config.scoreWeight * rolloutScale;
            if (combined > bestScore) {
                bestScore = combined;
                bestIndex = i;
            }
        }

        if (bestIndex < 0) {
            return null;
        }
        Moves chosen = candidates.get(bestIndex).move;
        debug("rollout choice: %s score=%.2f", chosen, bestScore);
        return chosen;
    }

    private void runRolloutLoop(Game game, int selfIndex, List<MoveCandidate> candidates,
                                DoubleAdder[] totals, DoubleAdder[] squares, LongAdder[] visits,
                                AtomicInteger totalRollouts, long deadline, RolloutConfig config,
                                double exploration) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int spins = 0;
        while (System.nanoTime() < deadline) {
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
            int attempt = totalRollouts.getAndIncrement();
            if (attempt >= config.maxRollouts) {
                break;
            }
            int candidateIndex = selectCandidateIndex(totals, visits, rng, exploration);
            double value = rolloutCandidate(game, selfIndex, candidates.get(candidateIndex).move, rng, config.plies);
            totals[candidateIndex].add(value);
            squares[candidateIndex].add(value * value);
            visits[candidateIndex].increment();
            if ((++spins & 0xFF) == 0) {
                Thread.yield();
            }
        }
    }

    int selectCandidateIndex(DoubleAdder[] totals, LongAdder[] visits, Random rng) {
        return selectCandidateIndex(totals, visits, rng, UCB_EXPLORATION);
    }

    int selectCandidateIndex(DoubleAdder[] totals, LongAdder[] visits, Random rng, double exploration) {
        int n = visits.length;
        long total = sumVisits(visits);
        for (int i = 0; i < n; i++) {
            if (visits[i].sum() == 0L) {
                return i;
            }
        }
        if (total <= 0) {
            return rng.nextInt(n);
        }
        double logTotal = Math.log(total);
        double best = Double.NEGATIVE_INFINITY;
        int bestIndex = rng.nextInt(n);
        for (int i = 0; i < n; i++) {
            long count = visits[i].sum();
            if (count <= 0) {
                continue;
            }
            double avg = totals[i].sum() / count;
            double ucb = avg + exploration * Math.sqrt(logTotal / count);
            if (ucb > best) {
                best = ucb;
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    private long sumVisits(LongAdder[] visits) {
        long total = 0L;
        for (LongAdder visit : visits) {
            total += visit.sum();
        }
        return total;
    }

    private List<MoveCandidate> topCandidates(List<MoveCandidate> candidates, int limit) {
        if (candidates.size() <= limit) {
            return candidates;
        }
        List<MoveCandidate> copy = new ArrayList<>(candidates);
        copy.sort((a, b) -> Double.compare(b.score, a.score));
        return copy.subList(0, Math.max(1, Math.min(limit, copy.size())));
    }

    private int candidateLimit(Game game) {
        int players = effectivePlayerCount(game);
        int extraPlayers = Math.max(0, players - 3);
        int limit = 12 + extraPlayers * 4;
        return Math.min(20, limit);
    }

    private double adaptiveUcb(Game game, Player self) {
        int playerCount = effectivePlayerCount(game);
        double exploration = UCB_EXPLORATION;
        if (playerCount >= 5) {
            exploration *= 1.18;
        } else if (playerCount >= 4) {
            exploration *= 1.12;
        } else if (playerCount == 3) {
            exploration *= 1.06;
        }
        double phase = lateGameFactor(game);
        exploration *= 1.0 - phase * 0.25;
        return clamp(exploration, 0.8, 2.6);
    }

    private double riskAdjustedValue(double mean, double variance, Game game) {
        double risk = riskAversion(game);
        return mean - variance * risk;
    }

    private double riskAversion(Game game) {
        int playerCount = effectivePlayerCount(game);
        double phase = lateGameFactor(game);
        double risk = 0.32 + (playerCount - 2) * 0.12;
        risk += phase * 0.18;
        return clamp(risk, 0.2, 1.3);
    }

    private double lateGameFactor(Game game) {
        int playerCount = effectivePlayerCount(game);
        int startStock = playerCount <= 4 ? 30 : 20;
        int minStock = Integer.MAX_VALUE;
        for (Player player : game.getPlayers()) {
            minStock = Math.min(minStock, player.getStockPile().size());
        }
        if (minStock == Integer.MAX_VALUE || startStock <= 0) {
            return 0.0;
        }
        double progress = 1.0 - Math.min(1.0, (double) minStock / startStock);
        return clamp(progress, 0.0, 1.0);
    }

    private double rolloutCandidate(Game game, int selfIndex, Moves firstMove, Random rng, int maxPlies) {
        Game sim = determinizeGame(game, selfIndex, rng);
        if (sim == null) {
            return -1.0;
        }
        Player simSelf = sim.getPlayers().get(selfIndex);
        double illegalPenalty = 0.0;

        Game.MoveResult result = sim.applyMove(firstMove, simSelf);
        if (!result.isApplied()) {
            if (result.isEndTurn()) {
                sim.refillHand(simSelf);
                sim.advanceTurn();
            } else {
                return -1.0;
            }
        } else {
            if (sim.gameOver()) {
                return evaluateStateNormalized(sim, simSelf);
            }
            if (result.isEndTurn()) {
                sim.refillHand(simSelf);
                sim.advanceTurn();
            } else if (simSelf.getHand().isEmpty()) {
                sim.refillHand(simSelf);
            }
        }

        simulateGreedySelfTurn(sim, simSelf);
        int plies = 0;
        while (plies < Math.max(1, maxPlies / 2) && !sim.gameOver()) {
            Player current = sim.getCurrentPlayer();
            Moves move = ROLLOUT_STRATEGY.determineMove(sim, current);
            Game.MoveResult res = sim.applyMove(move, current);
            if (!res.isApplied()) {
                if (res.isEndTurn()) {
                    sim.refillHand(current);
                } else {
                    illegalPenalty -= 0.1;
                }
                sim.advanceTurn();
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

        double value = evaluateStateNormalized(sim, simSelf) + illegalPenalty;
        return clamp(value, -1.0, 1.0);
    }

    /** Greedyly plays out the rest of simSelf's turn using engine semantics (only discard ends turn). */
    void simulateGreedySelfTurn(Game sim, Player simSelf) {
        while (!sim.gameOver()) {
            Moves best = pickGreedyTurnMove(sim, simSelf);
            if (best == null) {
                // No legal build plays; discard to end turn.
                Moves discard = chooseDiscardMoveHeuristic(sim, simSelf);
                if (discard == null) {
                    // Nothing to do.
                    sim.advanceTurn();
                    return;
                }
                Game.MoveResult res = sim.applyMove(discard, simSelf);
                sim.refillHand(simSelf);
                sim.advanceTurn();
                return;
            }
            Game.MoveResult res = sim.applyMove(best, simSelf);
            if (!res.isApplied()) {
                sim.advanceTurn();
                return;
            }
            if (sim.gameOver()) {
                return;
            }
            if (res.isEndTurn()) {
                sim.refillHand(simSelf);
                sim.advanceTurn();
                return;
            }
            if (simSelf.getHand().isEmpty()) {
                sim.refillHand(simSelf);
            }
        }
    }

    private Moves pickGreedyTurnMove(Game game, Player player) {
        int[] expected = expectedNextValues(game.getBoard());
        // Prefer stock if possible.
        Card stockTop = player.getStockPile().peekTopCard();
        if (canPlaceOnAnyBuild(stockTop, expected)) {
            int b = bestBuildIndex(game, player, stockTop, -1, -1);
            if (b >= 0) {
                return new StockMoves('s', b);
            }
        }
        // Discard -> build
        double bestScore = Double.NEGATIVE_INFINITY;
        Moves best = null;
        for (int d = 1; d <= player.SIZE; d++) {
            DiscardPile dp = player.getDiscardPile(d);
            Card top = dp.peekTopCard();
            if (top == null) continue;
            int b = bestBuildIndex(game, player, top, -1, d);
            if (b >= 0) {
                double score = continuationHeuristic(game, player, top, b, true);
                if (score > bestScore) {
                    bestScore = score;
                    best = new CardMoves('d', d, 'b', b);
                }
            }
        }
        // Hand -> build
        Hand hand = player.getHand();
        for (int h = 1; h <= hand.size(); h++) {
            Card card = hand.getCard(h);
            int b = bestBuildIndex(game, player, card, h, -1);
            if (b >= 0) {
                double score = continuationHeuristic(game, player, card, b, false);
                if (score > bestScore) {
                    bestScore = score;
                    best = new CardMoves('h', h, 'b', b);
                }
            }
        }
        return best;
    }

    private int bestBuildIndex(Game game, Player player, Card card, int handIndex, int discardIndex) {
        int[] expected = expectedNextValues(game.getBoard());
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        boolean aggressiveWilds = shouldSpendWilds(game, player);
        boolean stockCard = handIndex == -1 && discardIndex == -1;
        double urgency = stockUrgency(game, player);
        for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
            BuildPile bp = game.getBuildPile(b);
            if (!bp.canPlaceCard(card)) {
                continue;
            }
            double score = continuationHeuristic(game, player, card, b, handIndex == -1);
            score += pileCompletionBonus(bp, card);
            score += nextResourceBonus(game, player, b, expected, handIndex, discardIndex);
            if (!stockCard) {
                score += stockAlignmentScore(player, expected[b], nextExpected(expected[b]), urgency) * 0.6;
            }
            if (card.isWild() && stockCard) {
                score -= aggressiveWilds ? 10.0 : 30.0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = b;
            }
        }
        return best;
    }

    /**
     * Estimate how much playing this card to build pile b helps continue the turn.
     * Prefers stock (if flagged), piles that reset soon, and enabling follow-up plays.
     */
    private double continuationHeuristic(Game game, Player player, Card card, int buildIndex, boolean fromStockOrDiscard) {
        int[] expected = expectedNextValues(game.getBoard());
        int nextVal = nextExpected(expected[buildIndex]);
        double score = 0.0;
        boolean aggressiveWilds = shouldSpendWilds(game, player);
        if (fromStockOrDiscard) {
            score += 600.0; // bias to clear stock/discard first
            if (player.getStockPile().size() <= 2) {
                score += 300.0; // push to finish stock
            }
        }
        if (card.isWild()) {
            score += aggressiveWilds ? 12.0 : -5.0; // conserve or spend wilds based on urgency
        }
        // Reward if this play makes stock immediately playable
        Card stockTop = player.getStockPile().peekTopCard();
        if (matchesValue(stockTop, nextVal)) {
            score += 600.0;
        }
        if (matchesValue(stockTop, card != null && !card.isWild() ? card.getCardNumber() : -1)) {
            score += 400.0;
        }
        // Reward if hand/discard tops align with nextVal
        score += followUpPotential(player, nextVal);
        // Small bonus for leaving pile near reset (encourages cycle)
        if (expected[buildIndex] >= 10) {
            score += 40.0;
        }
        return score;
    }

    private double followUpPotential(Player player, int nextVal) {
        double score = 0.0;
        Hand hand = player.getHand();
        for (int h = 1; h <= hand.size(); h++) {
            if (matchesValue(hand.getCard(h), nextVal)) {
                score += 90.0;
            }
        }
        for (int d = 1; d <= player.SIZE; d++) {
            if (matchesValue(player.getDiscardPile(d).peekTopCard(), nextVal)) {
                score += 80.0;
            }
        }
        return score;
    }

    private double pileCompletionBonus(BuildPile bp, Card card) {
        if (bp.size() == 11) {
            return 260.0; // completes pile, resets to 1 and frees more plays
        }
        if (card.isWild() && bp.expectedNextValue() == 12) {
            return 150.0;
        }
        return 0.0;
    }

    private double nextResourceBonus(Game game, Player player, int buildIndex, int[] expected, int handIndex, int discardIndex) {
        int nextVal = nextExpected(expected[buildIndex]);
        double score = 0.0;
        // Hand follow-ups
        Hand hand = player.getHand();
        for (int h = 1; h <= hand.size(); h++) {
            if (h == handIndex) continue;
            if (matchesValue(hand.getCard(h), nextVal)) {
                score += 60.0;
            }
        }
        // Discard follow-ups
        for (int d = 1; d <= player.SIZE; d++) {
            if (d == discardIndex) continue;
            if (matchesValue(player.getDiscardPile(d).peekTopCard(), nextVal)) {
                score += 50.0;
            }
        }
        // Stock follow-up
        if (matchesValue(player.getStockPile().peekTopCard(), nextVal)) {
            score += 100.0;
        }
        return score;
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
        int completedSize = boardCopy.getCompletedPileSize();
        if (completedSize > 0) {
            List<Card> completed = new ArrayList<>(completedSize);
            for (int i = 0; i < completedSize; i++) {
                Card card = drawFromPool(pool);
                if (card == null) {
                    break;
                }
                completed.add(card);
            }
            boardCopy.replaceCompletedPile(completed);
        }
        boardCopy.replaceDrawPile(pool);
        pool.clear();

        Map<String, Integer> scoreByName = new HashMap<>();
        for (Map.Entry<Player, Integer> entry : game.getScores().entrySet()) {
            scoreByName.put(entry.getKey().getName(), entry.getValue());
        }
        return Game.createSimulation(simPlayers, boardCopy, game.getCurrentPlayerIndex(), scoreByName);
    }

    private List<Card> buildUnknownPool(Game game, int selfIndex, Random rng) {
        int[] remainingNumbers = new int[MAX_NUMBER + 1];
        Arrays.fill(remainingNumbers, COPIES_PER_NUMBER);
        int remainingWild = TOTAL_WILDS;

        // Prefer protocol-supplied tallies when available to avoid simulated hidden cards.
        if (seenTotal > 0) {
            for (int value = 1; value <= MAX_NUMBER; value++) {
                remainingNumbers[value] = Math.max(0, remainingNumbers[value] - Math.max(0, seenNumbers[value]));
            }
            remainingWild = Math.max(0, remainingWild - Math.max(0, seenWild));
        } else {
            VisibleTally visible = tallyVisible(game, game.getPlayers().get(selfIndex));
            for (int value = 1; value <= MAX_NUMBER; value++) {
                remainingNumbers[value] = Math.max(0, remainingNumbers[value] - visible.numbers[value]);
            }
            remainingWild = Math.max(0, remainingWild - visible.wild);
        }

        // Completed pile and all hidden cards are treated as unknown and stay in the pool.

        return buildPoolFromCounts(remainingNumbers, remainingWild, rng);
    }

    private static final Card[] SHARED_NUMBERS = buildSharedNumbers();
    private static final Card SHARED_WILD = new Card(-1, Card.CardColor.WILD);

    private static Card[] buildSharedNumbers() {
        Card[] cards = new Card[MAX_NUMBER + 1];
        for (int i = 1; i <= MAX_NUMBER; i++) {
            cards[i] = new Card(i, Card.CardColor.RED);
        }
        return cards;
    }

    private List<Card> buildPoolFromCounts(int[] remainingNumbers, int remainingWild, Random rng) {
        int total = remainingWild;
        for (int i = 1; i <= MAX_NUMBER; i++) {
            total += remainingNumbers[i];
        }
        List<Card> pool = new ArrayList<>(total);
        for (int value = 1; value <= MAX_NUMBER; value++) {
            int count = remainingNumbers[value];
            for (int i = 0; i < count; i++) {
                pool.add(SHARED_NUMBERS[value]);
            }
        }
        for (int i = 0; i < remainingWild; i++) {
            pool.add(SHARED_WILD);
        }
        Collections.shuffle(pool, rng);
        return pool;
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
        if (card.isWild()) {
            return SHARED_WILD;
        }
        int number = card.getCardNumber();
        if (number >= 1 && number <= MAX_NUMBER) {
            return SHARED_NUMBERS[number];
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
        int selfScore = game.getScore(self);
        int leaderScore = maxScore(game);
        int opponentCount = 0;
        int minOpponentStock = Integer.MAX_VALUE;
        int totalOpponentStock = 0;
        int opponentPlayableStock = 0;
        int opponentLowStockPressure = 0;
        int opponentCloseDistance = 0;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            int stock = player.getStockPile().size();
            totalOpponentStock += stock;
            minOpponentStock = Math.min(minOpponentStock, stock);
            int pressure = Math.max(0, 7 - stock);
            opponentLowStockPressure += pressure * pressure;
            Card stockTop = player.getStockPile().peekTopCard();
            if (canPlaceOnAnyBuild(stockTop, expected)) {
                opponentPlayableStock++;
            }
            int distance = minStockDistance(stockTop, expected);
            if (distance <= 2) {
                opponentCloseDistance += (3 - distance);
            }
            opponentCount++;
        }
        if (opponentCount == 0) {
            minOpponentStock = 0;
        }
        double avgOpponentStock = opponentCount > 0 ? (double) totalOpponentStock / opponentCount : 0.0;
        int playable = countPlayableCards(self, board);
        int wilds = countWilds(self.getHand());
        int selfDistance = minStockDistance(self.getStockPile().peekTopCard(), expected);
        double discardPotential = selfDiscardPotential(self, expected);
        int opponentDiscardPlayable = countOpponentDiscardPlayable(game, self, expected);
        double opponentDiscardPressure = opponentDiscardPressure(game, self, expected);
        double scoreLeadPenalty = Math.max(0, leaderScore - selfScore) * 0.7;
        double multiThreat = multiThreatScale(game);
        double urgency = stockUrgency(game, self);
        double rushThreshold = stockRushThreshold(game);

        double value = -selfStock * 240.0 * urgency
                + minOpponentStock * 150.0
                + avgOpponentStock * 35.0
                - selfDistance * 30.0 * urgency
                + playable * 26.0
                + wilds * (urgency >= rushThreshold ? 22.0 : 14.0)
                + discardPotential * (urgency >= rushThreshold ? 90.0 : 120.0)
                - opponentPlayableStock * 210.0 * multiThreat
                - opponentLowStockPressure * 55.0 * multiThreat
                - opponentCloseDistance * 140.0 * multiThreat
                - opponentDiscardPlayable * 90.0 * multiThreat
                - opponentDiscardPressure * 35.0 * multiThreat
                - scoreLeadPenalty;
        return clamp(value, -TERMINAL_SCORE, TERMINAL_SCORE);
    }

    private double evaluateStateNormalized(Game game, Player self) {
        double raw = evaluateState(game, self);
        double normalized = raw / TERMINAL_SCORE;
        return clamp(normalized, -1.0, 1.0);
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
            int distance = diff >= 0 ? diff : (MAX_NUMBER - exp + value);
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
        Player leader = findScoreLeader(game, player);
        int playerCount = effectivePlayerCount(game);
        double urgency = stockUrgency(game, player);
        double blockWeight = blockWeight(game, player, urgency, expected);
        for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
            BuildPile bp = board.getBuildPile(b);
            if (!bp.canPlaceCard(stockTop)) {
                continue;
            }
            int expectedAfter = nextExpected(expected[b]);
            double score = 1100.0 + 200.0 * (playerCount - 2);
            score += (urgency - 1.0) * 650.0;

            if (player.getStockPile().size() == 1) {
                score += 10000.0;
            }
            if (player.getStockPile().size() <= 3) {
                score += 1800.0 * urgency;
            }
            if (player.getStockPile().size() <= 5) {
                score += 900.0 * urgency;
            }

            score += continuationScore(expectedAfter) * (1.0 + (urgency - 1.0) * 0.3);
            score += blockOpponentScore(game, player, expected[b], expectedAfter) * blockWeight;
            score += leaderStockBlockScore(game, player, leader, expected, b) * blockWeight;
            score += pileCompletionBonus(bp, stockTop);
            score += 28.0 * estimateNextMoveCount(game, player, b, true, -1, -1) * urgency;

            candidates.add(new MoveCandidate(new StockMoves('s', b), score));
        }
    }

    private void addDiscardMoves(Game game, Player player, Board board, List<MoveCandidate> candidates) {
        int[] expected = expectedNextValues(board);
        Player leader = findScoreLeader(game, player);
        double urgency = stockUrgency(game, player);
        double blockWeight = blockWeight(game, player, urgency, expected);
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
                double score = 620.0;
                score += continuationScore(expectedAfter);
                score += stockAlignmentScore(player, expected[b], expectedAfter, urgency);
                score += blockOpponentScore(game, player, expected[b], expectedAfter) * blockWeight;
                score += leaderStockBlockScore(game, player, leader, expected, b) * blockWeight;
                score += selfStockEnableScore(player, expected, b) * urgency;
                score += pileCompletionBonus(bp, top);
                score += 16.0 * estimateNextMoveCount(game, player, b, false, -1, d) * urgency;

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
        Player leader = findScoreLeader(game, player);
        boolean aggressiveWilds = shouldSpendWilds(game, player);
        double urgency = stockUrgency(game, player);
        double blockWeight = blockWeight(game, player, urgency, expected);
        for (int h = 1; h <= hand.size(); h++) {
            Card card = hand.getCard(h);
            for (int b = 0; b < Board.BUILD_PILE_COUNT; b++) {
                BuildPile bp = board.getBuildPile(b);
                if (!bp.canPlaceCard(card)) {
                    continue;
                }

                int expectedAfter = nextExpected(expected[b]);
                double score = 420.0;
                score += continuationScore(expectedAfter);
                score += stockAlignmentScore(player, expected[b], expectedAfter, urgency);
                score += blockOpponentScore(game, player, expected[b], expectedAfter) * blockWeight;
                score += leaderStockBlockScore(game, player, leader, expected, b) * blockWeight;
                score += selfStockEnableScore(player, expected, b) * urgency;
                score += pileCompletionBonus(bp, card);
                score += 14.0 * estimateNextMoveCount(game, player, b, false, h, -1) * urgency;

                if (card.isWild()) {
                    score -= aggressiveWilds ? 5.0 : 80.0;
                }

                candidates.add(new MoveCandidate(new CardMoves('h', h, 'b', b), score));
            }
        }
    }

    private Moves chooseDiscardMove(Game game, Player player) {
        List<MoveCandidate> candidates = buildDiscardCandidates(game, player);
        if (candidates.isEmpty()) {
            return null;
        }
        List<MoveCandidate> decisionCandidates = topCandidates(candidates, candidateLimit(game));
        Moves monteCarlo = pickMonteCarloMove(game, player, decisionCandidates);
        return monteCarlo != null ? monteCarlo : pickBestCandidate(candidates);
    }

    private Moves chooseDiscardMoveHeuristic(Game game, Player player) {
        List<MoveCandidate> candidates = buildDiscardCandidates(game, player);
        if (candidates.isEmpty()) {
            return null;
        }
        return pickBestCandidate(candidates);
    }

    private List<MoveCandidate> buildDiscardCandidates(Game game, Player player) {
        Hand hand = player.getHand();
        if (hand.isEmpty()) {
            return Collections.emptyList();
        }
        int[] expected = expectedNextValues(game.getBoard());
        boolean hasNonWild = hand.getPile().stream().anyMatch(c -> c != null && !c.isWild());
        List<MoveCandidate> candidates = new ArrayList<>();

        for (int h = 1; h <= hand.size(); h++) {
            Card card = hand.getCard(h);
            boolean isWild = card.isWild();
            double usefulness = usefulnessScore(card, expected);
            double stockKeep = stockKeepValue(player, card, expected);

            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                Card top = dp.peekTopCard();
                double topUsefulness = top == null ? -1000.0 : usefulnessScore(top, expected);

                double coverPenalty = Math.max(0.0, topUsefulness - usefulness);
                double runBonus = 0.0;
                if (top != null) {
                    int dist = cyclicDistance(top, card);
                    runBonus = (7 - dist) * 6.0;
                }
                double wildPenalty = (isWild && hasNonWild) ? 150.0 : 0.0;
                double score = -usefulness - coverPenalty - dp.size() + runBonus - wildPenalty - stockKeep;

                candidates.add(new MoveCandidate(new CardMoves('h', h, 'd', d), score));
            }
        }

        return candidates;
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
        double scale = 1.0 + Math.max(0, effectivePlayerCount(game) - 2) * 0.35;
        double score = 0.0;
        if (expectedBefore >= 1 && expectedBefore <= MAX_NUMBER) {
            // Prefer moves that consume a number opponents need on their stock top.
            score += 70.0 * countOpponentsNeeding(game, self, expectedBefore);
        }
        if (expectedAfter >= 1 && expectedAfter <= MAX_NUMBER) {
            // Penalize leaving a number opponents can immediately use.
            score -= 50.0 * countOpponentsNeeding(game, self, expectedAfter);
        }
        score *= scale;
        score += immediateNextPressure(game, self, expectedBefore, expectedAfter, scale);
        if (score > 450.0) {
            return 450.0;
        }
        if (score < -450.0) {
            return -450.0;
        }
        return score;
    }

    private static double immediateNextPressure(Game game, Player self, int expectedBefore, int expectedAfter, double scale) {
        List<Player> players = game.getPlayers();
        if (players.isEmpty()) {
            return 0.0;
        }
        Player next = players.get((game.getCurrentPlayerIndex() + 1) % players.size());
        if (next == self) {
            return 0.0;
        }
        Card top = next.getStockPile().peekTopCard();
        if (top == null || top.isWild()) {
            return 0.0;
        }
        double score = 0.0;
        if (matchesValue(top, expectedBefore)) {
            score += 110.0 * scale;
            if (next.getStockPile().size() <= 5) {
                score += 80.0 * scale;
            }
        }
        if (matchesValue(top, expectedAfter)) {
            score -= 90.0 * scale;
        }
        return score;
    }

    private double leaderStockBlockScore(Game game, Player self, Player leader, int[] expected, int buildIndex) {
        if (leader == null || expected == null || buildIndex < 0 || buildIndex >= expected.length) {
            return 0.0;
        }
        Card leaderStock = leader.getStockPile().peekTopCard();
        if (leaderStock == null || leaderStock.isWild()) {
            return 0.0;
        }
        boolean before = canPlaceOnAnyBuild(leaderStock, expected);
        int[] expectedAfter = expected.clone();
        expectedAfter[buildIndex] = nextExpected(expectedAfter[buildIndex]);
        boolean after = canPlaceOnAnyBuild(leaderStock, expectedAfter);
        if (before == after) {
            return 0.0;
        }
        double threat = opponentThreatWeight(
                game.getScore(self),
                maxScore(game),
                leader,
                game
        );
        double scale = 1.0 + Math.max(0, effectivePlayerCount(game) - 2) * 0.35;
        double closeout = leader.getStockPile().size() <= 5 ? 1.25 : 1.0;
        return after ? -120.0 * threat * scale * closeout : 180.0 * threat * scale * closeout;
    }

    private double selfStockEnableScore(Player player, int[] expected, int buildIndex) {
        if (expected == null || buildIndex < 0 || buildIndex >= expected.length) {
            return 0.0;
        }
        Card stockTop = player.getStockPile().peekTopCard();
        if (stockTop == null || stockTop.isWild()) {
            return 0.0;
        }
        int stockVal = stockTop.getCardNumber();
        boolean playableBefore = canPlaceOnAnyBuild(stockTop, expected);
        int[] expectedAfter = expected.clone();
        expectedAfter[buildIndex] = nextExpected(expectedAfter[buildIndex]);
        boolean playableAfter = canPlaceOnAnyBuild(stockTop, expectedAfter);
        if (!playableBefore && playableAfter) {
            return 800.0;
        }
        if (playableBefore && !playableAfter) {
            return -400.0;
        }
        if (!playableBefore) {
            int distance = cyclicDistanceValue(expectedAfter[buildIndex], stockVal);
            return Math.max(0.0, 200.0 - distance * 30.0);
        }
        return 0.0;
    }

    private double stockUrgency(Game game, Player player) {
        int stock = player.getStockPile().size();
        int playerCount = effectivePlayerCount(game);
        int closingOpponents = 0;
        int minOpponentStock = Integer.MAX_VALUE;
        for (Player p : game.getPlayers()) {
            if (p == player) {
                continue;
            }
            int oppStock = p.getStockPile().size();
            minOpponentStock = Math.min(minOpponentStock, oppStock);
            if (oppStock <= 4) {
                closingOpponents++;
            }
        }
        if (minOpponentStock == Integer.MAX_VALUE) {
            minOpponentStock = 0;
        }
        double urgency = 1.0 + (playerCount - 2) * 0.18;
        urgency += Math.max(0, 8 - stock) * 0.12;
        urgency += closingOpponents * 0.22;
        if (minOpponentStock <= 3) {
            urgency += 0.18;
        }
        return Math.min(2.2, urgency);
    }

    private double stockRushThreshold(Game game) {
        int playerCount = effectivePlayerCount(game);
        double threshold = 1.35 - (playerCount - 2) * 0.05;
        return clamp(threshold, 1.1, 1.35);
    }

    private double blockWeight(Game game, Player self, double urgency, int[] expected) {
        int playerCount = effectivePlayerCount(game);
        double rushThreshold = stockRushThreshold(game);
        ThreatSnapshot threat = assessThreat(game, self, expected);
        double weight = 1.05 + (playerCount - 2) * 0.12;
        weight += threat.level * 0.35;
        if (urgency >= rushThreshold) {
            weight *= 0.9;
        }
        return clamp(weight, 0.85, 1.7);
    }

    private double stockAlignmentScore(Player player, int expectedBefore, int expectedAfter, double urgency) {
        Card stockTop = player.getStockPile().peekTopCard();
        if (stockTop == null || stockTop.isWild()) {
            return 0.0;
        }
        int stockVal = stockTop.getCardNumber();
        int distBefore = cyclicDistanceValue(expectedBefore, stockVal);
        int distAfter = cyclicDistanceValue(expectedAfter, stockVal);
        double score = (distBefore - distAfter) * 45.0 * urgency;
        if (distAfter == 0) {
            score += 300.0 * urgency;
        }
        return score;
    }

    private boolean shouldSpendWilds(Game game, Player player) {
        int stock = player.getStockPile().size();
        double urgency = stockUrgency(game, player);
        double rushThreshold = stockRushThreshold(game);
        if (stock <= 6) {
            return true;
        }
        int leaderStock = Integer.MAX_VALUE;
        int closingOpponents = 0;
        for (Player p : game.getPlayers()) {
            if (p == player) {
                continue;
            }
            int stockSize = p.getStockPile().size();
            leaderStock = Math.min(leaderStock, stockSize);
            if (stockSize <= 3) {
                closingOpponents++;
            }
        }
        if (urgency >= rushThreshold) {
            return true;
        }
        if (leaderStock <= 4 || closingOpponents >= 2) {
            return true;
        }
        if (game.getPlayers().size() >= 4 && stock <= 9) {
            return true;
        }
        int scoreGap = maxScore(game) - game.getScore(player);
        return scoreGap >= 150;
    }

    private static int cyclicDistance(Card top, Card incoming) {
        if (top == null || incoming == null || top.isWild() || incoming.isWild()) {
            return 6;
        }
        int t = top.getCardNumber();
        int v = incoming.getCardNumber();
        int diff = v - t;
        if (diff < 0) {
            diff += MAX_NUMBER;
        }
        return diff;
    }

    private static int cyclicDistanceValue(int from, int to) {
        int diff = to - from;
        if (diff < 0) {
            diff += MAX_NUMBER;
        }
        return diff;
    }

    private static int minStockDistance(Card stockTop, int[] expected) {
        if (stockTop == null) {
            return MAX_NUMBER;
        }
        if (stockTop.isWild()) {
            return 0;
        }
        int stockVal = stockTop.getCardNumber();
        int best = MAX_NUMBER;
        for (int exp : expected) {
            best = Math.min(best, cyclicDistanceValue(exp, stockVal));
        }
        return best;
    }

    private static int minDistanceToExpected(Card card, int[] expected) {
        if (card == null) {
            return MAX_NUMBER;
        }
        if (card.isWild()) {
            return 0;
        }
        int value = card.getCardNumber();
        int best = MAX_NUMBER;
        for (int exp : expected) {
            best = Math.min(best, cyclicDistanceValue(exp, value));
        }
        return best;
    }

    private double selfDiscardPotential(Player self, int[] expected) {
        double score = 0.0;
        for (int d = 1; d <= self.SIZE; d++) {
            DiscardPile pile = self.getDiscardPile(d);
            Card top = pile.peekTopCard();
            if (top == null) {
                continue;
            }
            int distance = minDistanceToExpected(top, expected);
            if (top.isWild()) {
                score += 1.8;
            } else if (distance == 0) {
                score += 1.6;
            } else if (distance <= 2) {
                score += 1.2 - distance * 0.2;
            } else if (distance <= 5) {
                score += 0.6 - distance * 0.08;
            }
            score -= pile.size() * 0.12;
        }
        return score;
    }

    private int countOpponentDiscardPlayable(Game game, Player self, int[] expected) {
        int count = 0;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            for (int d = 1; d <= player.SIZE; d++) {
                if (canPlaceOnAnyBuild(player.getDiscardPile(d).peekTopCard(), expected)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private double opponentDiscardPressure(Game game, Player self, int[] expected) {
        double pressure = 0.0;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            for (int d = 1; d <= player.SIZE; d++) {
                Card top = player.getDiscardPile(d).peekTopCard();
                if (top == null) {
                    continue;
                }
                int distance = minDistanceToExpected(top, expected);
                if (distance == 0) {
                    pressure += 1.0;
                } else if (distance <= 2) {
                    pressure += 0.6 - distance * 0.2;
                }
            }
        }
        return pressure;
    }

    private static double countOpponentsNeeding(Game game, Player self, int value) {
        int selfScore = game.getScore(self);
        int leaderScore = maxScore(game);
        double count = 0.0;
        for (Player p : game.getPlayers()) {
            if (p == self) {
                continue;
            }
            int stockSize = p.getStockPile().size();
            if (stockSize > 7) {
                continue;
            }
            // Smaller stock piles are more urgent to block.
            double pressure = 1.0 + Math.max(0, 7 - stockSize) * 0.55;
            Card stockTop = p.getStockPile().peekTopCard();
            if (matchesValue(stockTop, value)) {
                double stockBias = stockSize <= 3 ? 2.0 : 1.3;
                count += stockBias * pressure * opponentThreatWeight(selfScore, leaderScore, p, game);
            }
        }
        return count;
    }

    private static double opponentThreatWeight(int selfScore, int leaderScore, Player opponent, Game game) {
        int opponentScore = game.getScore(opponent);
        double leaderBonus = opponentScore == leaderScore ? 0.35 : 0.0;
        double leadOverSelf = Math.max(0, opponentScore - selfScore);
        double scoreFactor = 1.0 + leaderBonus + Math.min(0.6, leadOverSelf / 250.0);
        int stockSize = opponent.getStockPile().size();
        double stockFactor = 1.0 + Math.max(0, 6 - stockSize) * 0.08;
        return scoreFactor * stockFactor;
    }

    private static int maxScore(Game game) {
        int max = 0;
        for (Player player : game.getPlayers()) {
            max = Math.max(max, game.getScore(player));
        }
        return max;
    }

    private static Player findScoreLeader(Game game, Player self) {
        Player leader = null;
        int bestScore = Integer.MIN_VALUE;
        int bestStock = Integer.MAX_VALUE;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            int score = game.getScore(player);
            int stockSize = player.getStockPile().size();
            if (score > bestScore || (score == bestScore && stockSize < bestStock)) {
                bestScore = score;
                bestStock = stockSize;
                leader = player;
            }
        }
        return leader;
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
            int distance = diff >= 0 ? diff : (MAX_NUMBER - exp + value);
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

    private double stockKeepValue(Player player, Card card, int[] expected) {
        if (card == null || card.isWild()) {
            return 0.0;
        }
        Card stockTop = player.getStockPile().peekTopCard();
        if (stockTop == null || stockTop.isWild()) {
            return 0.0;
        }
        int cardVal = card.getCardNumber();
        int stockVal = stockTop.getCardNumber();
        double keep = 0.0;
        if (cardVal == stockVal) {
            keep += 220.0;
        }
        for (int exp : expected) {
            if (exp == cardVal) {
                keep += 120.0;
                if (nextExpected(exp) == stockVal) {
                    keep += 80.0;
                }
                break;
            }
        }
        return keep;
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

    private double multiThreatScale(Game game) {
        int extraPlayers = Math.max(0, effectivePlayerCount(game) - 2);
        return 1.0 + extraPlayers * 0.35;
    }

    private List<MoveCandidate> preferStockCandidates(List<MoveCandidate> candidates, Game game, Player self) {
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
        int playerCount = effectivePlayerCount(game);

        List<MoveCandidate> stockMoves = new ArrayList<>();
        List<MoveCandidate> nonStock = new ArrayList<>();
        for (MoveCandidate candidate : candidates) {
            if (candidate.move instanceof StockMoves) {
                stockMoves.add(candidate);
            } else {
                nonStock.add(candidate);
            }
        }

        double bestStockScore = Double.NEGATIVE_INFINITY;
        for (MoveCandidate candidate : stockMoves) {
            bestStockScore = Math.max(bestStockScore, candidate.score);
        }

        nonStock.sort((a, b) -> Double.compare(b.score, a.score));
        List<MoveCandidate> blended = new ArrayList<>(stockMoves);
        if (!nonStock.isEmpty()) {
            int[] expected = expectedNextValues(game.getBoard());
            ThreatSnapshot threat = assessThreat(game, self, expected);
            double urgency = stockUrgency(game, self);
            double margin = 420.0 - 70.0 * Math.min(4, playerCount - 2);
            margin -= (urgency - 1.0) * 180.0;
            margin += threat.closingOpponents * 40.0;
            margin += threat.playableOpponents * 30.0;
            margin += threat.level * 90.0;
            margin = Math.max(80.0, Math.min(520.0, margin));
            int keep = threat.level >= 0.9 ? 3 : 2;
            for (int i = 0; i < Math.min(keep, nonStock.size()); i++) {
                MoveCandidate candidate = nonStock.get(i);
                if (candidate.score + margin >= bestStockScore) {
                    blended.add(candidate);
                }
            }
        }
        return blended.isEmpty() ? stockMoves : blended;
    }

    private ThreatSnapshot assessThreat(Game game, Player self, int[] expected) {
        int closingOpponents = 0;
        int playableOpponents = 0;
        int minOpponentStock = Integer.MAX_VALUE;
        for (Player player : game.getPlayers()) {
            if (player == self) {
                continue;
            }
            int stockSize = player.getStockPile().size();
            minOpponentStock = Math.min(minOpponentStock, stockSize);
            if (stockSize <= 4) {
                closingOpponents++;
            }
            if (canPlaceOnAnyBuild(player.getStockPile().peekTopCard(), expected)) {
                playableOpponents++;
            }
        }
        if (minOpponentStock == Integer.MAX_VALUE) {
            minOpponentStock = 0;
        }
        double level = 0.0;
        level += closingOpponents * 0.28;
        level += playableOpponents * 0.22;
        level += Math.max(0, 6 - minOpponentStock) * 0.12;
        level += Math.max(0, effectivePlayerCount(game) - 2) * 0.04;
        level = Math.min(1.6, Math.max(0.0, level));
        return new ThreatSnapshot(closingOpponents, playableOpponents, level);
    }

    private static final class ThreatSnapshot {
        private final int closingOpponents;
        private final int playableOpponents;
        private final double level;

        private ThreatSnapshot(int closingOpponents, int playableOpponents, double level) {
            this.closingOpponents = closingOpponents;
            this.playableOpponents = playableOpponents;
            this.level = level;
        }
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
        int remaining = TOTAL_CARDS - seenTotal;
        return Math.max(0, remaining);
    }

    VisibleTally tallyVisible(Game game, Player self) {
        VisibleTally tally = new VisibleTally();
        Board board = game.getBoard();

        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            for (Card card : board.getBuildPile(i).getPile()) {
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

        for (Card card : self.getHand().getPile()) {
            tally.record(card);
        }

        return tally;
    }

    private static class MoveCandidate {
        private final Moves move;
        private final double score;

        private MoveCandidate(Moves move, double score) {
            this.move = move;
            this.score = score;
        }
    }

    /** Deterministic counting of visible cards; avoids relying on Card identity. */
    static final class VisibleTally {
        final int[] numbers = new int[MAX_NUMBER + 1];
        int wild;
        int total;

        void record(Card card) {
            if (card == null) {
                return;
            }
            total++;
            if (card.isWild()) {
                wild++;
                return;
            }
            int number = card.getCardNumber();
            if (number >= 1 && number <= MAX_NUMBER) {
                numbers[number]++;
            }
        }
    }

    private RolloutConfig rolloutConfig(Game game, Player player) {
        long baseBudgetMs = rolloutBudgetMs();
        if (baseBudgetMs <= 0 || MAX_ROLLOUTS <= 0 || ROLLOUT_PLIES <= 0) {
            return RolloutConfig.disabled();
        }
        int playerCount = effectivePlayerCount(game);
        int extraPlayers = Math.max(0, playerCount - 3);
        double criticality = positionCriticality(game, player);
        double scale = (1.0 + (extraPlayers * 0.5)) * criticality;
        scale = clamp(scale, 0.75, 1.25);
        long budget = Math.round(baseBudgetMs * scale);
        double rolloutScale = (1.0 + extraPlayers * 0.45) * criticality;
        rolloutScale = clamp(rolloutScale, 0.7, 1.6);
        int maxRollouts = (int) Math.round(MAX_ROLLOUTS * rolloutScale);
        int plies = ROLLOUT_PLIES + extraPlayers * 16 + (int) Math.round(criticality * 12.0);
        double scoreWeight = ROLLOUT_SCORE_WEIGHT * (1.0 + extraPlayers * 0.25 + (criticality - 1.0) * 0.1);
        budget = Math.max(1L, budget);
        maxRollouts = Math.max(1, maxRollouts);
        plies = Math.min(260, Math.max(1, plies));
        scoreWeight = Math.min(0.75, Math.max(0.08, scoreWeight));
        return new RolloutConfig(budget, maxRollouts, plies, scoreWeight);
    }

    private double positionCriticality(Game game, Player self) {
        if (self == null) {
            return 1.0;
        }
        int stock = self.getStockPile().size();
        int minOpponentStock = Integer.MAX_VALUE;
        int closingOpponents = 0;
        for (Player p : game.getPlayers()) {
            if (p == self) {
                continue;
            }
            int oppStock = p.getStockPile().size();
            minOpponentStock = Math.min(minOpponentStock, oppStock);
            if (oppStock <= 3) {
                closingOpponents++;
            }
        }
        if (minOpponentStock == Integer.MAX_VALUE) {
            minOpponentStock = 0;
        }
        double criticality = 0.85;
        criticality += Math.max(0, 9 - stock) * 0.04;
        criticality += Math.max(0, 5 - minOpponentStock) * 0.1;
        criticality += closingOpponents * 0.07;
        criticality += Math.max(0, effectivePlayerCount(game) - 3) * 0.05;
        return Math.min(1.6, Math.max(0.7, criticality));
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

//package Local;
//
//import Local.Model.Game;
//import Local.Model.Players.*;
//import Local.Model.piles.Hand;
//import Local.Model.piles.StockPile;
//import Local.View.LocalTuiView;
//
//
//import java.util.ArrayList;
//import java.util.Comparator;
//import java.util.List;
//import java.util.Map;
//
//public class Main {
//    public static void main(String[] args){
//        //Player human = new HumanPlayer("You", new Hand(), new StockPile());
//        Player cpu1 = new ComputerPlayer("CPU 1", new Hand(), new StockPile(), new SmartStrategy());
//        Player cpu2 = new ComputerPlayer("CPU 2", new Hand(), new StockPile(), new NaiveStrategy());
//        Player cpu3 = new ComputerPlayer("CPU 3", new Hand(), new StockPile(), new NaiveStrategy());
//        Player cpu4 = new ComputerPlayer("CPU 4", new Hand(), new StockPile(), new NaiveStrategy());
//        Player cpu5 = new ComputerPlayer("CPU 5", new Hand(), new StockPile(), new NaiveStrategy());
//        Player cpu6 = new ComputerPlayer("CPU 6", new Hand(), new StockPile(), new NaiveStrategy());
//
//        Game game = new Game(List.of(cpu1, cpu2, cpu3, cpu4));
//        //Game game = new Game(List.of(cpu1, cpu2, cpu3));
//        String handFocusName = cpu1.getName();
//        long lastRenderedProgress = -1L;
//        long lastRenderAt = 0L;
//        long minRenderNanos = 20_000_000L;
//        int noProgressTurns = 0;
//        int maxNoProgressTurns = Math.max(100, game.getPlayers().size() * 20);
//        Game.RoundResult forcedResult = null;
//        long longestTurnMs = 0L;
//        String longestTurnPlayer = null;
//        final long warnTurnMs = 25_000L;
//
//        while (!game.isMatchOver()) {
//            while (!game.gameOver()) {
//                long progressVersion = game.getProgressVersion();
//                boolean shouldRender = progressVersion != lastRenderedProgress
//                        || game.getCurrentPlayer() instanceof HumanPlayer;
//                long now = System.nanoTime();
//                if (shouldRender && now - lastRenderAt >= minRenderNanos) {
//                    LocalTuiView.printBoard(System.out, game, handFocusName);
//                    lastRenderedProgress = progressVersion;
//                    lastRenderAt = now;
//                }
//                long progressBefore = game.getProgressVersion();
//                Player turnPlayer = game.getCurrentPlayer();
//                long turnStart = System.nanoTime();
//                game.playOneTurn();
//                long turnElapsedMs = (System.nanoTime() - turnStart) / 1_000_000L;
//                if (turnElapsedMs > longestTurnMs) {
//                    longestTurnMs = turnElapsedMs;
//                    longestTurnPlayer = turnPlayer.getName();
//                }
//                if (turnElapsedMs > warnTurnMs && isSmartPlayer(turnPlayer)) {
//                    System.out.printf("SmartStrategy turn took %.2f s (%s)%n",
//                            turnElapsedMs / 1000.0, turnPlayer.getName());
//                }
//                long progressAfter = game.getProgressVersion();
//                if (progressAfter == progressBefore) {
//                    noProgressTurns++;
//                    if (noProgressTurns >= maxNoProgressTurns) {
//                        LocalTuiView.printBoard(System.out, game, handFocusName);
//                        System.out.println("\nStalemate detected for " + maxNoProgressTurns
//                                + " turns. Ending round.");
//                        forcedResult = game.resolveStalemate();
//                        break;
//                    }
//                } else {
//                    noProgressTurns = 0;
//                }
//            }
//
//            Game.RoundResult result = forcedResult != null ? forcedResult : game.finishRound();
//            System.out.println("\nRound over! Winner: " + result.getWinner().getName()
//                    + " (+" + result.getPointsAwarded() + ", total " + result.getTotalScore() + ")");
//
//            if (!game.isMatchOver()) {
//                game.startNewRound(result.getWinner());
//                lastRenderedProgress = -1L;
//                noProgressTurns = 0;
//                forcedResult = null;
//            }
//        }
//
//        System.out.println("\nMatch over! Winner: " + game.getMatchWinner().getName());
//        if (longestTurnPlayer != null) {
//            System.out.printf("Longest turn: %.2f s by %s%n",
//                    longestTurnMs / 1000.0, longestTurnPlayer);
//        }
//        printFinalStandings(game);
//    }
//
//    private static boolean isSmartPlayer(Player player) {
//        if (!(player instanceof ComputerPlayer)) {
//            return false;
//        }
//        Strategy strategy = ((ComputerPlayer) player).getStrategy();
//        return strategy instanceof SmartStrategy;
//    }
//
//    private static void printFinalStandings(Game game) {
//        List<Map.Entry<Player, Integer>> entries = new ArrayList<>(game.getScores().entrySet());
//        entries.sort(Comparator.<Map.Entry<Player, Integer>>comparingInt(Map.Entry::getValue)
//                .reversed()
//                .thenComparing(entry -> entry.getKey().getName()));
//
//        System.out.println("\nFinal standings:");
//        int place = 1;
//        for (Map.Entry<Player, Integer> entry : entries) {
//            System.out.println(place + ") " + entry.getKey().getName() + " - " + entry.getValue());
//            place++;
//        }
//    }
//}

package Local;

import Local.Model.Game;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.HumanPlayerAdvanced;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.Player;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.TuiViewAdvanced2;

import java.util.ArrayList;
import java.util.List;

public class MainAdvanced {
    public static void main(String[] args) {
        int players = 2;
        int humans = 0;

        try {
            if (args.length > 0) {
                players = Integer.parseInt(args[0]);
            }
            if (args.length > 1) {
                humans = Integer.parseInt(args[1]);
            }
        } catch (NumberFormatException e) {
            System.out.println("Usage: java Local.MainAdvanced [players] [humans]");
            return;
        }

        if (players < 2 || players > 6) {
            System.out.println("Players must be between 2 and 6.");
            return;
        }
        if (humans < 0 || humans > players) {
            System.out.println("Humans must be between 0 and players.");
            return;
        }

        List<Player> allPlayers = new ArrayList<>();
        for (int i = 1; i <= humans; i++) {
            String name = humans == 1 ? "You" : "P" + i;
            allPlayers.add(new HumanPlayerAdvanced(name, new Hand(), new StockPile()));
        }
        int botCount = players - humans;
        for (int i = 1; i <= botCount; i++) {
            allPlayers.add(new ComputerPlayer("CPU " + i, new Hand(), new StockPile(), new NaiveStrategy()));
        }

        Game game = new Game(allPlayers);

        while (!game.isMatchOver()) {
            while (!game.gameOver()) {
                TuiViewAdvanced2.printBoard(System.out, game);
                game.playOneTurn();
            }

            Game.RoundResult result = game.finishRound();
            System.out.println("\nRound over! Winner: " + result.getWinner().getName()
                    + " (+" + result.getPointsAwarded() + ", total " + result.getTotalScore() + ")");

            if (!game.isMatchOver()) {
                game.startNewRound(result.getWinner());
            }
        }

        System.out.println("\nMatch over! Winner: " + game.getMatchWinner().getName());
    }
}

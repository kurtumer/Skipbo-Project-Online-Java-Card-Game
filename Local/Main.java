package Local;

import Local.Model.Game;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.HumanPlayer;
import Local.Model.Players.NaiveStrategy;
import Local.Model.Players.Player;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.TuiView;

import java.util.List;

public class Main {
    public static void main(String[] args){
        //Player human = new HumanPlayer("You", new Hand(), new StockPile());
        Player cpu1 = new ComputerPlayer("CPU 1", new Hand(), new StockPile(), new NaiveStrategy());
        Player cpu2 = new ComputerPlayer("CPU 2", new Hand(), new StockPile(), new NaiveStrategy());

        Game game = new Game(List.of(cpu1, cpu2));

        while (!game.isMatchOver()) {
            while (!game.gameOver()) {
                TuiView.printBoard(System.out, game);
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

package Local;

import Local.Model.Game;
import Local.Model.Players.*;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;
import Local.View.TuiView;

import java.util.List;

public class Main {
    public static void main(String[] args){
        //Player human = new HumanPlayer("You", new Hand(), new StockPile());
        Player cpu1 = new ComputerPlayer("CPU 1", new Hand(), new StockPile(), new SmartStrategy());
        Player cpu2 = new ComputerPlayer("CPU 2", new Hand(), new StockPile(), new NaiveStrategy());
        Player cpu3 = new ComputerPlayer("CPU 3", new Hand(), new StockPile(), new NaiveStrategy());
        Player cpu4 = new ComputerPlayer("CPU 4", new Hand(), new StockPile(), new NaiveStrategy());
        Player cpu5 = new ComputerPlayer("CPU 5", new Hand(), new StockPile(), new NaiveStrategy());
        Player cpu6 = new ComputerPlayer("CPU 6", new Hand(), new StockPile(), new NaiveStrategy());

        Game game = new Game(List.of(cpu1, cpu2, cpu3, cpu4, cpu5, cpu6));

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

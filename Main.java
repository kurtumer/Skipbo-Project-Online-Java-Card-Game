import Model.Game;
import Model.Players.ComputerPlayer;
import Model.Players.HumanPlayer;
import Model.Players.NaiveStrategy;
import Model.Players.Player;
import Model.piles.Hand;
import Model.piles.StockPile;
import View.TuiView;

import java.util.List;

public class Main {
    public static void main(String[] args){
        Player human = new HumanPlayer("You", new Hand(), new StockPile());
        Player cpu = new ComputerPlayer("CPU 1", new Hand(), new StockPile(), new NaiveStrategy());

        Game game = new Game(List.of(human, cpu));

        while (!game.gameOver()) {
            TuiView.printBoard(System.out, game);
            game.playOneTurn();
        }

        System.out.println("\nGame over! Winner: " + game.getCurrentPlayer().getName());
    }
}

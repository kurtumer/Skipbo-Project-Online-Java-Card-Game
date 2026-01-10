package View;

import Model.Game;
import Model.Players.Player;

import java.io.PrintStream;

public class TuiView {
    public static void printBoard(PrintStream out, Game game) {
        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());


    }
}

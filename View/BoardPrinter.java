package View;

import Model.Game;
import Model.Players.Player;

import java.io.PrintStream;

public class BoardPrinter {
    public static void printBoard(PrintStream out, Game game) {
        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex()); // indetifies which player takes turn
        printHeader(out); // prints Top banner / title / legend for commands
        for (Player player : game.getPlayers()) {
            if (!player.equals(currentPlayer)) { //print non-current player info: name, discard piles, stock piles

                printPlayer(
                        out,
                        player.getName(),
                        game.getDiscardPiles().get(player),
                        game.getStockPiles().get(player) );
            }
            }
        printSeperator(out); // divides the interface line between player summaries and the shared board area.

        printBuildingPiles(out, game.getBuildingPiles()); //prints out the building piles

        printSeperator(out); //separates the interface between building piles and current player info


        printPlayer( //prints current player info: name, discardpile, stockpile
                out,
                currentPlayer.getName(),
                game.getDiscardPiles().get(currentPlayer),
                game.getStockPiles().get(currentPlayer));

        printHand(out, game.getHand().get(currentPlayer));

        printFooter(out);


        }

    private static void printHeader(PrintStream out) {
        out.println("=== SKIP-BO MULTIPLAYER ===");
    }

    private static void printSeperator(PrintStream out) {
        out.println("----------------------------------------");
    }



}

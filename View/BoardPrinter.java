package View;

import Model.Game;
import Model.Players.Player;
import Model.piles.DiscardPile;
import Model.piles.StockPile;

import java.io.PrintStream;
import java.util.List;

public class BoardPrinter {

    private static final int WIDTH = 80; //the width of a menu should be constant

    public static void printBoard(PrintStream out, Game game) {


        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());// indetifies which player takes turn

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

    public static void printHeader(PrintStream out) { //prints header of the game that shows "SKIP-BO MULTIPLAYER"
        out.println("┌─────────────────────────────────────────────────────────────────────────────┐");
        out.println("│                               SKIP-BO MULTIPLAYER                           │");
        out.println("└─────────────────────────────────────────────────────────────────────────────┘");
    }

    private static void printSeperator(PrintStream out) {
        out.println("----------------------------------------");
    }

    public static void printPlayer(PrintStream out,
                                   String name,
                                   List<DiscardPile> discardPiles,
                                   StockPile stockPile) {

        StringBuilder line1 = new StringBuilder();
        StringBuilder line2 = new StringBuilder();
        StringBuilder line3 = new StringBuilder();
    }

    private static String rightPad(String string, int length, char pad) {
        if (string == null) string = "";
        if (string.length() >= length) return string.substring(0, length);

        int repeatCount = length - string.length();
        return string + String.valueOf(pad).repeat(repeatCount);
    }



}

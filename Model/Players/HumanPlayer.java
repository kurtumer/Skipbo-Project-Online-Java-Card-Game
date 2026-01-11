package Model.Players;

import Model.Board;
import Model.Moves.CardMoves;
import Model.Moves.Moves;
import Model.Moves.StockMoves;
import Model.piles.Hand;
import Model.piles.StockPile;

import java.util.Locale;
import java.util.Scanner;

public class HumanPlayer extends Player{

    private static final Scanner INPUT = new Scanner(System.in);

    public HumanPlayer(String name, Hand hand, StockPile stockPile) {
        super(name, hand, stockPile);
    }

    @Override
    public Moves determineMove(Board board) {
        while (true) {
            System.out.print("> Enter move (type 'help' for options): ");
            String line = INPUT.nextLine();
            if (line == null) {
                return null;
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.equalsIgnoreCase("help")) {
                printHelp();
                continue;
            }

            Moves move = parseMove(line, board);
            if (move != null) {
                return move;
            }

            System.out.println("Could not understand move. Example: 'stock 1' or 'hand 2 build 3'.");
        }
    }
    /// * @return true for HumanPlayer


    public boolean isHuman(){
        return true;
    }

    /// @return the player's name

    private Moves parseMove(String line, Board board) {
        String[] parts = line.toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length == 0) {
            return null;
        }

        // stock <build>
        if (parts[0].equals("s") || parts[0].equals("stock")) {
            if (parts.length < 2) return null;
            int buildIdx = parseIndex(parts[1], 1, Board.BUILD_PILE_COUNT);
            if (buildIdx < 0) return null;
            return new StockMoves('s', buildIdx - 1);
        }

        // hand <index> build <build>
        if (parts[0].equals("h") || parts[0].equals("hand")) {
            if (parts.length < 3) return null;
            int handIdx = parseIndex(parts[1], 1, getHand().size());
            if (handIdx < 0) return null;

            if (parts[2].equals("b") || parts[2].equals("build")) {
                if (parts.length < 4) return null;
                int buildIdx = parseIndex(parts[3], 1, Board.BUILD_PILE_COUNT);
                if (buildIdx < 0) return null;
                return new CardMoves('h', handIdx, 'b', buildIdx - 1);
            }

            if (parts[2].equals("d") || parts[2].equals("discard")) {
                if (parts.length < 4) return null;
                int discardIdx = parseIndex(parts[3], 1, SIZE);
                if (discardIdx < 0) return null;
                return new CardMoves('h', handIdx, 'd', discardIdx);
            }
        }

        // discard <index> build <build>
        if (parts[0].equals("d") || parts[0].equals("discard")) {
            if (parts.length < 3) return null;
            int discardIdx = parseIndex(parts[1], 1, SIZE);
            if (discardIdx < 0) return null;

            String destination = parts[2];
            if (destination.equals("b") || destination.equals("build")) {
                if (parts.length < 4) return null;
                int buildIdx = parseIndex(parts[3], 1, Board.BUILD_PILE_COUNT);
                if (buildIdx < 0) return null;
                return new CardMoves('d', discardIdx, 'b', buildIdx - 1);
            }
        }

        return null;
    }

    private int parseIndex(String token, int min, int max) {
        try {
            int value = Integer.parseInt(token);
            if (value < min || value > max) {
                System.out.printf("Index must be between %d and %d.%n", min, max);
                return -1;
            }
            return value;
        } catch (NumberFormatException e) {
            System.out.println("Not a number: " + token);
            return -1;
        }
    }

    private void printHelp() {
        System.out.println("Commands:");
        System.out.println("  stock <build#>                  - play stock top to build pile (1-4)");
        System.out.println("  hand <index> build <build#>     - play hand card to build");
        System.out.println("  hand <index> discard <pile#>    - discard hand card to a discard pile (1-4) and end turn");
        System.out.println("  discard <pile#> build <build#>  - play top of discard pile to build");
    }
}

package View;

import Model.Game;
import Model.Players.Player;
import Model.Board;
import Model.Card;
import Model.piles.BuildPile;
import Model.piles.DiscardPile;
import Model.piles.Hand;
import Model.piles.StockPile;

import java.io.PrintStream;

public class TuiView {
    public static void printBoard(PrintStream out, Game game) {
        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());

        out.println();
        out.println("===== Skip-Bo =====");
        out.println("Current player: " + currentPlayer.getName());

        // Draw pile info
        int drawPileSize = game.getBoard().getDrawPile().size();
        out.println("Draw pile: " + drawPileSize + " cards remaining");

        // Build piles
        out.println("\nBuild piles (1-4):");
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            BuildPile pile = game.getBuildPile(i);
            Card top = pile.peekTopCard();
            String topLabel = cardLabel(top);
            out.printf("  %d) %s (size %d, next %d)%n",
                    i + 1, topLabel, pile.size(), pile.expectedNextValue());
        }

        // Player info
        out.println("\nPlayers:");
        for (Player player : game.getPlayers()) {
            boolean isCurrent = player == currentPlayer;
            StockPile stock = player.getStockPile();

            out.printf("%s %s | stock: %d (top %s)%n",
                    isCurrent ? "->" : "  ",
                    player.getName(),
                    stock.size(),
                    cardLabel(stock.peekTopCard()));

            out.print("     discards: ");
            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                out.printf("[%d:%s] ", d, cardLabel(dp.peekTopCard()));
            }
            out.println();

            if (isCurrent) {
                printHand(out, player.getHand());
            }
        }

        out.println("\nCommands:");
        out.println("  stock <build#>                  - play stock top to build pile (1-4)");
        out.println("  hand <index> build <build#>     - play hand card to build");
        out.println("  hand <index> discard <pile#>    - discard hand card to a discard pile (1-4) and end turn");
        out.println("  discard <pile#> build <build#>  - play top of discard pile to build");
    }

    private static void printHand(PrintStream out, Hand hand) {
        out.print("     hand: ");
        for (int i = 1; i <= hand.size(); i++) {
            out.printf("[%d:%s] ", i, cardLabel(hand.getCard(i)));
        }
        if (hand.isEmpty()) {
            out.print("(empty)");
        }
        out.println();
    }

    private static String cardLabel(Card card) {
        if (card == null) {
            return "--";
        }
        if (card.isWild()) {
            return "WILD";
        }
        String colorInitial = switch (card.getCardColor()) {
            case BLUE -> "B";
            case RED -> "R";
            case GREEN -> "G";
            case YELLOW -> "Y";
            case WILD -> "W";
        };
        return colorInitial + card.getCardNumber();
    }
}

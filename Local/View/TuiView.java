package Local.View;

import Local.Model.Game;
import Local.Model.Players.ComputerPlayer;
import Local.Model.Players.Player;
import Local.Model.Players.SmartStrategy;
import Local.Model.Board;
import Local.Model.Card;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

import java.io.PrintStream;

public class TuiView {
    public static void printBoard(PrintStream out, Game game) {
        printBoard(out, game, null);
    }

    public static void printBoard(PrintStream out, Game game, String handFocusName) {
        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());
        boolean focusEnabled = false;
        if (handFocusName != null) {
            for (Player player : game.getPlayers()) {
                if (handFocusName.equals(player.getName())) {
                    focusEnabled = true;
                    break;
                }
            }
        }

        out.println();
        out.println("===== Skip-Bo =====");
        out.println("Current player: " + currentPlayer.getName() + smartBotSuffix(currentPlayer));

        // Draw pile info
        int drawPileSize = game.getBoard().getDrawPile().size();
        int completedSize = game.getBoard().getCompletedPileSize();
        out.println("Draw pile: " + drawPileSize + " cards remaining");
        out.println("Completed pile: " + completedSize + " cards");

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
                    player.getName() + smartBotSuffix(player),
                    stock.size(),
                    cardLabel(stock.peekTopCard()));

            out.print("     discards: ");
            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                out.printf("[%d:%s] ", d, cardLabel(dp.peekTopCard()));
            }
            out.println();

            boolean showHand = focusEnabled
                    ? handFocusName.equals(player.getName())
                    : isCurrent;
            if (showHand) {
                printHand(out, player.getHand());
            }
        }
    }
    //commit issue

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

    private static String smartBotSuffix(Player player) {
        if (player instanceof ComputerPlayer cpu && cpu.getStrategy() instanceof SmartStrategy) {
            return " [SMART BOT]";
        }
        return "";
    }
    //commit issue
}

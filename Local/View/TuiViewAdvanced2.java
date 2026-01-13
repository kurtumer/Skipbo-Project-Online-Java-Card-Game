package Local.View;

import Local.Model.Game;
import Local.Model.Players.Player;
import Local.Model.Board;
import Local.Model.Card;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

import java.io.PrintStream;

public class TuiViewAdvanced2 {
    private static final int DIVIDER_WIDTH = 80;

    public static void printBoard(PrintStream out, Game game) {
        // Clear screen (optional, can be removed if not desired)
        clearScreen(out);

        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());

        // Print title
        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO MULTIPLAYER" + AnsiColors.RESET);
        out.println();

        // Section 1: Other Players
        printOtherPlayers(out, game, currentPlayer);

        // Divider
        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        // Section 2: Building Piles and Draw Pile
        printBuildingPiles(out, game);

        // Divider
        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        // Section 3: Current Player
        printCurrentPlayer(out, currentPlayer);

        out.println();
    }

    private static void clearScreen(PrintStream out) {
        // ANSI escape code to clear screen and move cursor to top
        out.print("\033[2J\033[H");
        out.flush();
    }

    private static void printOtherPlayers(PrintStream out, Game game, Player currentPlayer) {
        for (Player player : game.getPlayers()) {
            if (player == currentPlayer) {
                continue; // Skip current player, they'll be shown in their own section
            }

            out.print(AnsiColors.BOLD_WHITE + "You (" + player.getName() + ")" + AnsiColors.RESET);
            out.println();

            // Stock Pile - always show with green borderA

            StockPile stock = player.getStockPile();
            Card stockTop = stock.peekTopCard();
            String prefix = "  Stock Pile: ";
            out.print(prefix);

            String[] cardLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();

            out.println(cardLines[0]);

            indent(out, prefix);
            out.print(cardLines[1]);
            out.println(" Stock: " + stock.size());

            indent(out, prefix);
            out.println(cardLines[2]);


            // Discard Piles

            String[][] discardCardLines = new String[player.SIZE][];
            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                Card top = dp.peekTopCard();
                if (top != null) {
                    discardCardLines[d - 1] = renderCardLines(top);
                } else {
                    discardCardLines[d - 1] = renderEmptyCardLines();
                }
            }
            // Print discard piles side by side
            for (int line = 0; line < 3; line++) {
                if (line == 0) {
                    out.print("  Discard Piles: ");
                } else {
                    out.print("                 ");
                }
                for (int d = 0; d < player.SIZE; d++) {
                    out.print(discardCardLines[d][line] + " ");
                }
                out.println();
            }
            out.println();
        }
    }

    private static void printBuildingPiles(PrintStream out, Game game) {
        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
        out.println();

        // Draw Pile
        int drawPileSize = game.getBoard().getDrawPile().size();
        String prefix = "Draw: ";
        out.print(prefix);

        String[] drawLines = (drawPileSize > 0) ? renderDrawPileLines() : renderEmptyCardLines();

        out.println(drawLines[0]);                 // first line right after "Draw: "
        out.println(" ".repeat(prefix.length()) + drawLines[1]); // indent second line
        out.println(" ".repeat(prefix.length()) + drawLines[2]); // indent third line
        out.println();

        // Building Piles - labels
        out.print("     ");
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            out.print((i + 1) + "       "); // Align with card width (5 chars + 3 spaces)
        }
        out.println();

        // Building Piles - cards (multi-line)
        String[][] buildCardLines = new String[Board.BUILD_PILE_COUNT][];
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            BuildPile pile = game.getBuildPile(i);
            Card top = pile.peekTopCard();
            if (top != null) {
                buildCardLines[i] = renderCardLines(top);
            } else {
                buildCardLines[i] = renderEmptyCardLines();
            }
        }
        // Print with spacing
        for (int line = 0; line < 3; line++) {
            out.print("     ");
            for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
                out.print(buildCardLines[i][line] + "   ");
            }
            out.println();
        }
    }

    private static void printCurrentPlayer(PrintStream out, Player currentPlayer) {
        out.print(AnsiColors.BOLD_WHITE + "You (" + currentPlayer.getName() + ")" + AnsiColors.RESET);
        out.println();

        // Stock Pile - always show with green border
        StockPile stock = currentPlayer.getStockPile();
        Card stockTop = stock.peekTopCard();

        String prefix = "  Stock Pile: ";
        out.print(prefix);

        String[] cardLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();

        out.println(cardLines[0]);

        indent(out, prefix);
        out.print(cardLines[1]);
        out.println(" Stock: " + stock.size());

        indent(out, prefix);
        out.println(cardLines[2]);


        // Discard Piles

        String[][] discardCardLines = new String[currentPlayer.SIZE][];
        for (int d = 1; d <= currentPlayer.SIZE; d++) {
            DiscardPile dp = currentPlayer.getDiscardPile(d);
            Card top = dp.peekTopCard();
            if (top != null) {
                discardCardLines[d - 1] = renderCardLines(top);
            } else {
                discardCardLines[d - 1] = renderEmptyCardLines();
            }
        }
        // Print discard piles side by side
        for (int line = 0; line < 3; line++) {
            if (line == 0) {
                out.print("  Discard Piles: ");
            } else {
                out.print("                 ");
            }
            for (int d = 0; d < currentPlayer.SIZE; d++) {
                out.print(discardCardLines[d][line] + " ");
            }
            out.println();
        }

        // Hand
        out.println();
        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);
        Hand hand = currentPlayer.getHand();
        if (hand.isEmpty()) {
            out.println("  (empty)");
        } else {
            // Print cards using multi-line rendering + put index into the top border line
            String[][] cardLinesss = new String[hand.size()][];

            for (int i = 1; i <= hand.size(); i++) {
                Card card = hand.getCard(i);
                cardLinesss[i - 1] = renderCardLines(card);

                String idx = String.valueOf(i);
                cardLinesss[i - 1][0] = cardLinesss[i - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
            }

            printCardsSideBySide(out, cardLinesss);
        }
    }

    /**
     * Render a stock card with green border (for stock piles)
     * Returns array of 3 lines for proper multi-line display
     */
    private static String[] renderStockCardLines(Card card) {
        if (card == null) {
            return renderEmptyCardLines();
        }

        // Stock cards always use green border
        String colorCode = AnsiColors.GREEN;

        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());

        String[] lines = new String[3];
        int width = 5;

        // Top line: ┌───┐
        lines[0] = colorCode +
                AnsiColors.BOX_TOP_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_TOP_RIGHT +
                AnsiColors.RESET;

        // Middle line: │SB│ or │ 5│
        int padding = (width - 2 - cardValue.length()) / 2;
        String spacesBefore = " ".repeat(padding);
        String spacesAfter = " ".repeat(width - 2 - padding - cardValue.length());
        lines[1] = colorCode + AnsiColors.BOX_VERTICAL +
                spacesBefore +
                AnsiColors.WHITE + cardValue + colorCode +
                spacesAfter +
                AnsiColors.BOX_VERTICAL +
                AnsiColors.RESET;

        // Bottom line: └───┘
        lines[2] = colorCode +
                AnsiColors.BOX_BOTTOM_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_BOTTOM_RIGHT +
                AnsiColors.RESET;

        return lines;
    }

    /**
     * Render a card as a colored box with the card value inside
     * Returns array of 3 lines for proper multi-line display
     */
    private static String[] renderCardLines(Card card) {
        if (card == null) {
            return renderEmptyCardLines();
        }

        String colorCode = card.isWild()
                ? AnsiColors.MAGENTA
                : AnsiColors.getCardColor(card.getCardColor());

        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());

        String[] lines = new String[3];
        int width = 5;

        // Top line: ┌───┐
        lines[0] = colorCode +
                AnsiColors.BOX_TOP_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_TOP_RIGHT +
                AnsiColors.RESET;

        // Middle line: │SB│ or │ 5│
        int padding = (width - 2 - cardValue.length()) / 2;
        String spacesBefore = " ".repeat(padding);
        String spacesAfter = " ".repeat(width - 2 - padding - cardValue.length());
        lines[1] = colorCode + AnsiColors.BOX_VERTICAL +
                spacesBefore +
                AnsiColors.WHITE + cardValue + colorCode +
                spacesAfter +
                AnsiColors.BOX_VERTICAL +
                AnsiColors.RESET;

        // Bottom line: └───┘
        lines[2] = colorCode +
                AnsiColors.BOX_BOTTOM_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_BOTTOM_RIGHT +
                AnsiColors.RESET;

        return lines;
    }

    /**
     * Render a card inline (compact single-line for simple cases)
     */
    private static String renderCard(Card card) {
        if (card == null) {
            return renderEmptyCard();
        }

        String colorCode = card.isWild()
                ? AnsiColors.MAGENTA
                : AnsiColors.getCardColor(card.getCardColor());

        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());

        // Compact single-line: [SB] or [ 5] with colored brackets
        return colorCode + "[" +
                String.format("%-2s", cardValue) +
                "]" + AnsiColors.RESET;
    }

    /**
     * Render an empty card slot (single line)
     */
    private static String renderEmptyCard() {
        return AnsiColors.WHITE + "[ ]" + AnsiColors.RESET;
    }

    /**
     * Render empty card lines (multi-line)
     */
    private static String[] renderEmptyCardLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│   │" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;
    }

    /**
     * Render the draw pile (showing a stack pattern) - multi-line
     */
    private static String[] renderDrawPileLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│###│" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;
    }

    /**
     * Render the draw pile (single line version)
     */
    private static String renderDrawPile() {
        return AnsiColors.WHITE + "[#]" + AnsiColors.RESET;
    }

    /**
     * Print multiple cards side by side using their line arrays
     */
    private static void printCardsSideBySide(PrintStream out, String[][] cardArrays) {
        int maxLines = 3;
        for (int line = 0; line < maxLines; line++) {
            for (String[] cardLines : cardArrays) {
                if (line < cardLines.length) {
                    out.print(cardLines[line] + " ");
                } else {
                    out.print("     "); // 5 spaces for empty line
                }
            }
            out.println();
        }
    }
    private static String indentToAfter(String prefix) {
        // +1 because you usually print a space after the label
        return " ".repeat(prefix.length());
    }

    private static void indent(PrintStream out, String prefix) {
        out.print(" ".repeat(prefix.length()));
    }
    //commit issue

}

package Local.View;

import Local.Model.Board;
import Local.Model.Card;
import Local.Model.Game;
import Local.Model.Players.Player;
import Local.Model.piles.BuildPile;
import Local.Model.piles.DiscardPile;
import Local.Model.piles.Hand;
import Local.Model.piles.StockPile;

import java.io.PrintStream;

import static Local.View.TuiRenderUtil.clearScreen;
import static Local.View.TuiRenderUtil.indent;
import static Local.View.TuiRenderUtil.printCardsSideBySide;
import static Local.View.TuiRenderUtil.renderDrawPileLines;
import static Local.View.TuiRenderUtil.renderEmptyCardLines;

public final class LocalTuiView {
    private static final int DIVIDER_WIDTH = 80;

    private LocalTuiView() { }

    public static void printBoard(PrintStream out, Game game) {
        clearScreen(out);

        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());

        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO MULTIPLAYER" + AnsiColors.RESET);
        out.println();

        printOtherPlayers(out, game, currentPlayer);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        printBuildingPiles(out, game);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        printCurrentPlayer(out, currentPlayer);

        out.println();
    }

    private static void printOtherPlayers(PrintStream out, Game game, Player currentPlayer) {
        for (Player player : game.getPlayers()) {
            if (player == currentPlayer) continue;

            out.println(AnsiColors.BOLD_WHITE + "Player (" + player.getName() + ")" + AnsiColors.RESET);

            // Stock pile
            StockPile stock = player.getStockPile();
            Card stockTop = stock.peekTopCard();

            String prefix = "  Stock Pile: ";
            out.print(prefix);

            String[] stockLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();
            out.println(stockLines[0]);

            indent(out, prefix);
            out.print(stockLines[1]);
            out.println(" Stock: " + stock.size());

            indent(out, prefix);
            out.println(stockLines[2]);

            // Discard piles
            String[][] discardCardLines = new String[player.SIZE][];
            for (int d = 1; d <= player.SIZE; d++) {
                DiscardPile dp = player.getDiscardPile(d);
                Card top = dp.peekTopCard();

                discardCardLines[d - 1] = (top != null) ? renderCardLines(top) : renderEmptyCardLines();

                String idx = String.valueOf(d);
                discardCardLines[d - 1][0] = discardCardLines[d - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
            }

            out.println("  Discard Piles:");
            for (int line = 0; line < 3; line++) {
                out.print("                 ");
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

        // Draw pile
        int drawPileSize = game.getBoard().getDrawPile().size();
        String prefix = "Draw: ";
        out.print(prefix);

        String[] drawLines = (drawPileSize > 0) ? renderDrawPileLines() : renderEmptyCardLines();
        out.println(drawLines[0]);
        indent(out, prefix);
        out.println(drawLines[1]);
        indent(out, prefix);
        out.println(drawLines[2]);
        out.println();

        // Labels
        out.print("     ");
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            out.print((i + 1) + "       ");
        }
        out.println();

        // Tops
        String[][] buildCardLines = new String[Board.BUILD_PILE_COUNT][];
        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
            BuildPile pile = game.getBuildPile(i);
            Card top = pile.peekTopCard();
            buildCardLines[i] = (top != null) ? renderCardLines(top) : renderEmptyCardLines();
        }

        for (int line = 0; line < 3; line++) {
            out.print("     ");
            for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
                out.print(buildCardLines[i][line] + "   ");
            }
            out.println();
        }
    }

    private static void printCurrentPlayer(PrintStream out, Player currentPlayer) {
        out.println(AnsiColors.BOLD_WHITE + "You (" + currentPlayer.getName() + ")" + AnsiColors.RESET);

        // Stock pile
        StockPile stock = currentPlayer.getStockPile();
        Card stockTop = stock.peekTopCard();

        String prefix = "  Stock Pile: ";
        out.print(prefix);

        String[] stockLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();
        out.println(stockLines[0]);

        indent(out, prefix);
        out.print(stockLines[1]);
        out.println(" Stock: " + stock.size());

        indent(out, prefix);
        out.println(stockLines[2]);

        // Discard piles
        String[][] discardCardLines = new String[currentPlayer.SIZE][];
        for (int d = 1; d <= currentPlayer.SIZE; d++) {
            DiscardPile dp = currentPlayer.getDiscardPile(d);
            Card top = dp.peekTopCard();

            discardCardLines[d - 1] = (top != null) ? renderCardLines(top) : renderEmptyCardLines();

            String idx = String.valueOf(d);
            discardCardLines[d - 1][0] = discardCardLines[d - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
        }

        out.println("  Discard Piles:");
        for (int line = 0; line < 3; line++) {
            out.print("                 ");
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
            return;
        }

        String[][] handLines = new String[hand.size()][];
        for (int i = 1; i <= hand.size(); i++) {
            Card card = hand.getCard(i);
            handLines[i - 1] = renderCardLines(card);

            String idx = String.valueOf(i);
            handLines[i - 1][0] = handLines[i - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
        }
        printCardsSideBySide(out, handLines);
    }

    // ----------------------------
    // Local-only card rendering
    // ----------------------------

    private static String[] renderStockCardLines(Card card) {
        if (card == null) return renderEmptyCardLines();
        String value = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
        return renderCardLines(value, AnsiColors.GREEN);
    }

    private static String[] renderCardLines(Card card) {
        if (card == null) return renderEmptyCardLines();

        String colorCode = card.isWild()
                ? AnsiColors.MAGENTA
                : AnsiColors.getCardColor(card.getCardColor());

        String value = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
        return renderCardLines(value, colorCode);
    }

    /**
     * Local copy of the 2-argument renderer so LocalTuiView does not depend on the util
     * having renderCardLines(String, String). This prevents the “expected 1 argument but found 2”
     * signature mismatch.
     */
    private static String[] renderCardLines(String value, String colorCode) {
        if (value == null) return renderEmptyCardLines();

        String[] lines = new String[3];
        int width = 5;

        lines[0] = colorCode +
                AnsiColors.BOX_TOP_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_TOP_RIGHT +
                AnsiColors.RESET;

        int padding = (width - 2 - value.length()) / 2;
        String spacesBefore = " ".repeat(Math.max(0, padding));
        String spacesAfter = " ".repeat(Math.max(0, width - 2 - padding - value.length()));

        lines[1] = colorCode + AnsiColors.BOX_VERTICAL +
                spacesBefore +
                colorCode + value +
                spacesAfter +
                AnsiColors.BOX_VERTICAL +
                AnsiColors.RESET;

        lines[2] = colorCode +
                AnsiColors.BOX_BOTTOM_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_BOTTOM_RIGHT +
                AnsiColors.RESET;

        return lines;
    }
}

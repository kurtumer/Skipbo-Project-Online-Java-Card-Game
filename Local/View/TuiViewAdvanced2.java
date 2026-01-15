package Local.View;

import networking.RemoteGameState;

import java.io.PrintStream;

/**
 * Console renderer for the network client.
 */
public class TuiViewAdvanced2 {
    private static final int DIVIDER_WIDTH = 80;

    public static void printBoard(PrintStream out, RemoteGameState state, String localPlayer) {
        clearScreen(out);

        if (!state.isStarted()) {
            out.println("Waiting for game to start...");
            return;
        }

        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO ONLINE" + AnsiColors.RESET);
        String currentTurn = state.getCurrentTurn();
        if (currentTurn != null && !currentTurn.isBlank()) {
            String label = currentTurn.equals(localPlayer) ? "You" : currentTurn;
            out.println("Turn: " + label);
        }
        if (state.isYourTurn()) {
            out.println(AnsiColors.BOLD_YELLOW + ">>> YOUR TURN <<<" + AnsiColors.RESET);
        }
        String statusLine = state.isYourTurn() ? "Your turn." : statusForTurn(currentTurn);
        if (statusLine != null) {
            out.println("State: " + statusLine);
        }
        String lastMove = state.getLastMove();
        if (lastMove != null) {
            out.println("Last move: " + lastMove);
        }
        String lastEvent = state.getLastEvent();
        if (lastEvent != null
                && (lastMove == null || !lastEvent.equals(lastMove))
                && (statusLine == null || !lastEvent.equals(statusLine))) {
            out.println("Info: " + lastEvent);
        }
        out.println();

        printOtherPlayers(out, state, localPlayer);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        printBuildingPiles(out, state);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        printCurrentPlayer(out, state, localPlayer);

        printScores(out, state);

        out.println();
    }

    private static void clearScreen(PrintStream out) {
        // ANSI escape code to clear screen and move cursor to top
        out.print("\033[2J\033[H");
        out.flush();
    }

    private static void printOtherPlayers(PrintStream out, RemoteGameState state, String localPlayer) {
        int nameWidth = 0;
        for (String name : state.getPlayers()) {
            if (!name.equals(localPlayer)) {
                nameWidth = Math.max(nameWidth, name.length());
            }
        }
        if (nameWidth == 0) {
            return;
        }

        out.println(AnsiColors.BOLD_WHITE + "Other Players" + AnsiColors.RESET);
        for (String name : state.getPlayers()) {
            if (name.equals(localPlayer)) {
                continue;
            }
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            if (view == null) {
                continue;
            }

            String paddedName = String.format("%-" + nameWidth + "s", view.name);
            String stockToken = formatRemoteStockToken(view);
            String stockCount = formatCount(view.stockCount);
            String discards = formatDiscardRow(view.discardTops);
            out.println("  " + paddedName
                    + "  Stock: " + stockToken + " (" + stockCount + ")"
                    + "  Discards: " + discards);
        }
        out.println();
    }

    private static void printBuildingPiles(PrintStream out, RemoteGameState state) {
        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
        out.println();

        String prefix = "Draw: ";
        out.print(prefix);

        String[] drawLines = renderDrawPileLines();

        out.println(drawLines[0]);
        indent(out, prefix);
        out.println(drawLines[1]);
        indent(out, prefix);
        out.println(drawLines[2]);
        out.println();

        out.print("     ");
        for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
            out.print((i + 1) + "       ");
        }
        out.println();

        RemoteGameState.BuildPileView[] piles = state.getBuildPiles();
        String[][] buildCardLines = new String[RemoteGameState.BUILD_PILES][];
        for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
            buildCardLines[i] = renderTokenLines(piles[i].topToken, null);
        }
        for (int line = 0; line < 3; line++) {
            out.print("     ");
            for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
                out.print(buildCardLines[i][line] + "   ");
            }
            out.println();
        }
    }

    private static void printCurrentPlayer(PrintStream out, RemoteGameState state, String localPlayer) {
        RemoteGameState.PlayerView view = state.getPlayerView(localPlayer);
        if (view == null) {
            out.println("You (" + localPlayer + ")");
            return;
        }
        out.print(AnsiColors.BOLD_WHITE + "You (" + view.name + ")" + AnsiColors.RESET);
        out.println();

        String prefix = "  Stock Pile: ";
        out.print(prefix);
        String[] stockLines = renderRemoteStockLines(view);

        out.println(stockLines[0]);

        indent(out, prefix);
        out.print(stockLines[1]);
        out.println(" Stock: " + formatCount(view.stockCount));

        indent(out, prefix);
        out.println(stockLines[2]);

        String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
        for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
            discardCardLines[d] = renderTokenLines(view.discardTops[d], null);
            String idx = String.valueOf(d + 1);
            discardCardLines[d][0] = discardCardLines[d][0].replace("┌───┐", "┌─" + idx + "─┐");
        }
        out.println("  Discard Piles:");
        for (int line = 0; line < 3; line++) {
            out.print("                 ");
            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
                out.print(discardCardLines[d][line] + " ");
            }
            out.println();
        }

        out.println();
        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);
        if (state.getHand().isEmpty()) {
            out.println("  (empty)");
        } else {
            String[][] cardLines = new String[state.getHand().size()][];

            for (int i = 0; i < state.getHand().size(); i++) {
                String token = state.getHand().get(i);
                cardLines[i] = renderTokenLines(token, null);

                String idx = String.valueOf(i + 1);
                cardLines[i][0] = cardLines[i][0].replace("┌───┐", "┌─" + idx + "─┐");
            }

            printCardsSideBySide(out, cardLines);
        }
    }

    private static void printScores(PrintStream out, RemoteGameState state) {
        if (state.getPlayers().isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder("Scores:");
        String separator = "  ";
        for (String name : state.getPlayers()) {
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            int score = view != null && view.score != null ? view.score : 0;
            if (sb.length() > "Scores:".length()) {
                sb.append(separator);
            } else {
                sb.append(' ');
            }
            sb.append(name).append('.').append(score);
        }
        out.println();
        out.println(sb.toString());
    }

    private static String[] renderCardLines(String value, String colorCode) {
        if (value == null) {
            return renderEmptyCardLines();
        }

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

    private static String[] renderTokenLines(String token, String colorOverride) {
        if (token == null || token.equals("X")) {
            return renderEmptyCardLines();
        }
        String value = displayToken(token);
        String color = colorOverride != null ? colorOverride : colorForToken(token);
        return renderCardLines(value, color);
    }

    private static String[] renderRemoteStockLines(RemoteGameState.PlayerView view) {
        String token = view.stockTop;
        if ((token == null || token.equals("X")) && view.stockCount != null && view.stockCount > 0) {
            return renderCardLines("??", AnsiColors.GREEN);
        }
        return renderTokenLines(token, AnsiColors.GREEN);
    }

    private static String formatRemoteStockToken(RemoteGameState.PlayerView view) {
        String token = view.stockTop;
        if ((token == null || token.equals("X")) && view.stockCount != null && view.stockCount > 0) {
            return "??";
        }
        return formatPileToken(token);
    }

    private static String formatDiscardRow(String[] discardTops) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < RemoteGameState.DISCARD_PILES; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String token = discardTops != null && i < discardTops.length ? discardTops[i] : null;
            sb.append('[').append(i + 1).append(':').append(formatPileToken(token)).append(']');
        }
        return sb.toString();
    }

    private static String formatPileToken(String token) {
        if (token == null || token.equals("X")) {
            return "--";
        }
        return displayToken(token);
    }

    private static String displayToken(String token) {
        String value = token.trim().toUpperCase();
        if (value.startsWith("SB")) {
            String suffix = value.substring(2);
            if (!suffix.isEmpty()) {
                return suffix;
            }
            return "SB";
        }
        return value;
    }

    private static String colorForToken(String token) {
        String value = token.trim().toUpperCase();
        if (value.startsWith("SB")) {
            return AnsiColors.MAGENTA;
        }
        return AnsiColors.WHITE;
    }

    private static String statusForTurn(String currentTurn) {
        if (currentTurn == null || currentTurn.isBlank()) {
            return "Waiting for turn.";
        }
        return "Waiting for " + currentTurn + ".";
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
     * Print multiple cards side by side using their line arrays
     */
    private static void printCardsSideBySide(PrintStream out, String[][] cardArrays) {
        int maxLines = 3;
        for (int line = 0; line < maxLines; line++) {
            for (String[] cardLines : cardArrays) {
                if (cardLines == null || line >= cardLines.length) {
                    out.print("     "); // 5 spaces for empty line
                } else {
                    out.print(cardLines[line] + " ");
                }
            }
            out.println();
        }
    }

    private static void indent(PrintStream out, String prefix) {
        out.print(" ".repeat(prefix.length()));
    }

    private static String formatCount(Integer count) {
        return count == null ? "?" : count.toString();
    }

}

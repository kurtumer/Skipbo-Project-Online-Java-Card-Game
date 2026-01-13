package networking;

import Local.View.AnsiColors;

import java.io.PrintStream;
import java.util.List;

public class AdvancedTuiView {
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
        out.print("\033[2J\033[H");
        out.flush();
    }

    private static void printOtherPlayers(PrintStream out, RemoteGameState state, String localPlayer) {
        List<String> players = state.getPlayers();
        for (String name : players) {
            if (name.equals(localPlayer)) {
                continue;
            }
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            if (view == null) {
                continue;
            }

            out.println(AnsiColors.BOLD_WHITE + "Player (" + view.name + ")" + AnsiColors.RESET);

            String stockLabel = "  Stock Pile: ";
            out.print(stockLabel);
            String[] stockLines = renderStockLines(view);
            out.println(stockLines[0]);
            indent(out, stockLabel);
            out.print(stockLines[1]);
            out.println(" Stock: " + formatCount(view.stockCount));
            indent(out, stockLabel);
            out.println(stockLines[2]);

            String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
                discardCardLines[d] = renderCardLines(view.discardTops[d], null);
            }

            for (int line = 0; line < 3; line++) {
                out.print(line == 0 ? "  Discard Piles: " : "                 ");
                for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
                    out.print(discardCardLines[d][line] + " ");
                }
                out.println();
            }
            out.println();
        }
    }

    private static void printBuildingPiles(PrintStream out, RemoteGameState state) {
        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
        out.println();

        String drawPrefix = "Draw: ";
        out.print(drawPrefix);
        String[] drawLines = renderDrawPileLines();
        out.println(drawLines[0]);
        indent(out, drawPrefix);
        out.println(drawLines[1]);
        indent(out, drawPrefix);
        out.println(drawLines[2]);
        out.println();

        out.print("     ");
        for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
            out.print((i + 1) + "       ");
        }
        out.println();

        RemoteGameState.BuildPileView[] piles = state.getBuildPiles();
        String[][] buildLines = new String[piles.length][];
        for (int i = 0; i < piles.length; i++) {
            buildLines[i] = renderCardLines(piles[i].topToken, null);
        }

        for (int line = 0; line < 3; line++) {
            out.print("     ");
            for (int i = 0; i < piles.length; i++) {
                out.print(buildLines[i][line] + "   ");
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
        out.println(AnsiColors.BOLD_WHITE + "You (" + view.name + ")" + AnsiColors.RESET);

        String stockLabel = "  Stock Pile: ";
        out.print(stockLabel);
        String[] stockLines = renderStockLines(view);
        out.println(stockLines[0]);
        indent(out, stockLabel);
        out.print(stockLines[1]);
        out.println(" Stock: " + formatCount(view.stockCount));
        indent(out, stockLabel);
        out.println(stockLines[2]);

        String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
        for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
            discardCardLines[d] = renderCardLines(view.discardTops[d], null);
        }
        for (int line = 0; line < 3; line++) {
            out.print(line == 0 ? "  Discard Piles: " : "                 ");
            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
                out.print(discardCardLines[d][line] + " ");
            }
            out.println();
        }

        out.println();
        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);
        List<String> hand = state.getHand();
        if (hand.isEmpty()) {
            out.println("  (empty)");
            return;
        }

        String[][] handLines = new String[hand.size()][];
        for (int i = 0; i < hand.size(); i++) {
            handLines[i] = renderCardLines(hand.get(i), null);
            String idx = String.valueOf(i + 1);
            handLines[i][0] = handLines[i][0].replace("┌───┐", "┌─" + idx + "─┐");
        }
        printCardsSideBySide(out, handLines);
    }

    private static void printScores(PrintStream out, RemoteGameState state) {
        List<String> players = state.getPlayers();
        if (players.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(AnsiColors.BOLD_WHITE).append("Scores:").append(AnsiColors.RESET).append(" ");
        for (String name : players) {
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            int score = view != null && view.score != null ? view.score : 0;
            sb.append(name).append(".").append(score).append("  ");
        }
        out.println();
        out.println(sb.toString().trim());
    }

    private static String[] renderStockLines(RemoteGameState.PlayerView view) {
        String token = view.stockTop;
        if ((token == null || token.equals("X")) && view.stockCount != null && view.stockCount > 0) {
            return renderUnknownCardLines(AnsiColors.GREEN);
        }
        return renderCardLines(token, AnsiColors.GREEN);
    }

    private static String[] renderUnknownCardLines(String color) {
        return renderCardLines("??", color);
    }

    private static String[] renderCardLines(String token, String colorOverride) {
        if (token == null || token.equals("X")) {
            return renderEmptyCardLines();
        }
        String value = displayValue(token);
        String color = colorOverride != null ? colorOverride : (isWild(token) ? AnsiColors.MAGENTA : AnsiColors.WHITE);

        int width = 5;
        String[] lines = new String[3];

        lines[0] = color + AnsiColors.BOX_TOP_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_TOP_RIGHT +
                AnsiColors.RESET;

        int padding = (width - 2 - value.length()) / 2;
        String spacesBefore = " ".repeat(Math.max(0, padding));
        String spacesAfter = " ".repeat(Math.max(0, width - 2 - padding - value.length()));
        lines[1] = color + AnsiColors.BOX_VERTICAL +
                spacesBefore +
                AnsiColors.WHITE + value + color +
                spacesAfter +
                AnsiColors.BOX_VERTICAL +
                AnsiColors.RESET;

        lines[2] = color + AnsiColors.BOX_BOTTOM_LEFT +
                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
                AnsiColors.BOX_BOTTOM_RIGHT +
                AnsiColors.RESET;

        return lines;
    }

    private static String displayValue(String token) {
        if (token == null) {
            return "";
        }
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

    private static boolean isWild(String token) {
        if (token == null) {
            return false;
        }
        return token.trim().toUpperCase().startsWith("SB");
    }

    private static String[] renderEmptyCardLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│   │" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;
    }

    private static String[] renderDrawPileLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│###│" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;
    }

    private static void printCardsSideBySide(PrintStream out, String[][] cardArrays) {
        for (int line = 0; line < 3; line++) {
            for (String[] cardLines : cardArrays) {
                out.print(cardLines[line] + " ");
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

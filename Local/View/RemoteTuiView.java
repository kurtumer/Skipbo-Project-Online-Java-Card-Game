package Local.View;

import networking.RemoteGameState;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import static Local.View.TuiRenderUtil.*;

public final class RemoteTuiView {

    private static final int DIVIDER_WIDTH = 80;

    private RemoteTuiView() { }

    public static void printBoard(PrintStream out, RemoteGameState state, String localPlayer) {
        clearScreen(out);

        if (state == null || !state.isStarted()) {
            out.println("Waiting for game to start...");
            return;
        }

        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO ONLINE" + AnsiColors.RESET);
        out.println();

        // Section 1: Other players (wrapped blocks)
        printOtherPlayers(out, state, localPlayer);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        // Section 2: Building piles
        printBuildingPiles(out, state);

        out.println(AnsiColors.divider(DIVIDER_WIDTH));

        // Section 3: Current player
        printCurrentPlayer(out, state, localPlayer);

        // Scores
        printScores(out, state);

        // Turn/status/last move/event footer (ONLY ONCE)
        out.println();

        String currentTurn = state.getCurrentTurn();
        if (currentTurn != null && !currentTurn.isBlank()) {
            String label = currentTurn.equals(localPlayer) ? "You" : formatRemoteName(currentTurn);
            out.println("Turn: " + label);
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
    }

    // ----------------------------
    // Section 1: Other players
    // ----------------------------

    private static void printOtherPlayers(PrintStream out, RemoteGameState state, String localPlayer) {
        List<String[]> blocks = new ArrayList<>();

        for (String name : state.getPlayers()) {
            if (name == null) continue;
            if (name.equals(localPlayer)) continue;

            RemoteGameState.PlayerView view = state.getPlayerView(name);
            if (view == null) continue;

            blocks.add(buildOtherPlayerBlock(view));
        }

        // Same behavior as your TuiViewAdvanced2 remote version:
        // 3 columns, separator contains a colored vertical bar.
        printBlocksWrapped(out, blocks, 3, "   " + AnsiColors.WHITE + "│" + AnsiColors.RESET + "   ");
    }

    private static String[] buildOtherPlayerBlock(RemoteGameState.PlayerView view) {
        List<String> lines = new ArrayList<>();

        lines.add(AnsiColors.BOLD_WHITE + "Player (" + formatRemoteName(view.name) + ")" + AnsiColors.RESET);

        // Stock pile
        String prefix = "  Stock Pile: ";
        String[] stockLines = renderRemoteStockLines(view);

        lines.add(prefix + stockLines[0]);
        lines.add(indentToAfter(prefix) + stockLines[1] + " Stock: " + formatCount(view.stockCount));
        lines.add(indentToAfter(prefix) + stockLines[2]);

        // Discard piles
        lines.add("  Discard Piles:");

        String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
        for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
            discardCardLines[d] = renderTokenLines(view.discardTops[d], null);
            String idx = String.valueOf(d + 1);
            discardCardLines[d][0] = discardCardLines[d][0].replace("┌───┐", "┌─" + idx + "─┐");
        }

        for (int line = 0; line < 3; line++) {
            StringBuilder sb = new StringBuilder("                 ");
            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
                sb.append(discardCardLines[d][line]).append(" ");
            }
            lines.add(sb.toString().stripTrailing());
        }

        return lines.toArray(new String[0]);
    }

    // ----------------------------
    // Section 2: Building piles
    // ----------------------------

    private static void printBuildingPiles(PrintStream out, RemoteGameState state) {
        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
        out.println();

        String prefix = "Draw: ";
        out.print(prefix);

        // Your remote version always rendered draw pile as the stack pattern.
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
            String topToken = (piles != null && piles[i] != null) ? piles[i].topToken : "X";
            buildCardLines[i] = renderTokenLines(topToken, null);
        }

        for (int line = 0; line < 3; line++) {
            out.print("     ");
            for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
                out.print(buildCardLines[i][line] + "   ");
            }
            out.println();
        }
    }

    // ----------------------------
    // Section 3: Current player
    // ----------------------------

    private static void printCurrentPlayer(PrintStream out, RemoteGameState state, String localPlayer) {
        RemoteGameState.PlayerView view = state.getPlayerView(localPlayer);
        if (view == null) {
            out.println(AnsiColors.BOLD_WHITE + "You (" + formatRemoteName(localPlayer) + ")" + AnsiColors.RESET);
            out.println("  (No player data)");
            return;
        }

        out.println(AnsiColors.BOLD_WHITE + "You (" + formatRemoteName(view.name) + ")" + AnsiColors.RESET);

        // Stock
        String prefix = "  Stock Pile: ";
        out.print(prefix);

        String[] stockLines = renderRemoteStockLines(view);
        out.println(stockLines[0]);

        indent(out, prefix);
        out.print(stockLines[1]);
        out.println(" Stock: " + formatCount(view.stockCount));

        indent(out, prefix);
        out.println(stockLines[2]);

        // Discards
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

        // Hand
        out.println();
        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);

        List<String> handSnapshot = state.getHand();
        if (handSnapshot == null || handSnapshot.isEmpty()) {
            out.println("  (empty)");
            return;
        }

        String[][] handLines = new String[handSnapshot.size()][];
        for (int i = 0; i < handSnapshot.size(); i++) {
            String token = handSnapshot.get(i);
            handLines[i] = renderTokenLines(token, null);

            String idx = String.valueOf(i + 1);
            handLines[i][0] = handLines[i][0].replace("┌───┐", "┌─" + idx + "─┐");
        }

        printCardsSideBySide(out, handLines);
    }

    // ----------------------------
    // Scores + footer helpers
    // ----------------------------

    private static void printScores(PrintStream out, RemoteGameState state) {
        if (state.getPlayers() == null || state.getPlayers().isEmpty()) return;

        StringBuilder sb = new StringBuilder("Scores:");
        String separator = "  ";

        for (String name : state.getPlayers()) {
            RemoteGameState.PlayerView view = state.getPlayerView(name);
            int score = (view != null && view.score != null) ? view.score : 0;

            if (sb.length() > "Scores:".length()) sb.append(separator);
            else sb.append(' ');

            sb.append(formatRemoteName(name)).append('.').append(score);
        }

        out.println();
        out.println(sb.toString());
    }

    private static String formatRemoteName(String name) {
        if (name == null || name.isBlank()) return "";
        return name;
    }

    private static String statusForTurn(String currentTurn) {
        if (currentTurn == null || currentTurn.isBlank()) {
            return "Waiting for turn.";
        }
        return "Waiting for " + formatRemoteName(currentTurn) + ".";
    }

    private static String formatCount(Integer count) {
        return count == null ? "?" : count.toString();
    }

    /**
     * Remote stock rendering rule copied from your TuiViewAdvanced2:
     * if top is unknown but count>0 => show "??" in green.
     */
    private static String[] renderRemoteStockLines(RemoteGameState.PlayerView view) {
        String token = view.stockTop;
        if ((token == null || token.equals("X")) && view.stockCount != null && view.stockCount > 0) {
            return renderCardLines("??", AnsiColors.GREEN);
        }
        return renderTokenLines(token, AnsiColors.GREEN);
    }

    /**
     * Local copy of the 2-arg box renderer to avoid depending on util having it.
     * (Same trick as in LocalTuiView.)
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

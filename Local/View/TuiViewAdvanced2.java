//package Local.View;
//
//import Local.Model.Game;
//import Local.Model.Players.Player;
//import Local.Model.Board;
//import Local.Model.Card;
//import Local.Model.piles.BuildPile;
//import Local.Model.piles.DiscardPile;
//import Local.Model.piles.Hand;
//import Local.Model.piles.StockPile;
//
//import networking.RemoteGameState;
//
//import java.io.PrintStream;
//
//public class TuiViewAdvanced2 {
//    private static final int DIVIDER_WIDTH = 80;
//
//    public static void printBoard(PrintStream out, Game game) {
//        // Clear screen (optional, can be removed if not desired)
//        clearScreen(out);
//
//        Player currentPlayer = game.getPlayers().get(game.getCurrentPlayerIndex());
//
//        // Print title
//        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO MULTIPLAYER" + AnsiColors.RESET);
//        out.println();
//
//        // Section 1: Other Players
//        printOtherPlayers(out, game, currentPlayer);
//
//        // Divider
//        out.println(AnsiColors.divider(DIVIDER_WIDTH));
//
//        // Section 2: Building Piles and Draw Pile
//        printBuildingPiles(out, game);
//
//        // Divider
//        out.println(AnsiColors.divider(DIVIDER_WIDTH));
//
//        // Section 3: Current Player
//        printCurrentPlayer(out, currentPlayer);
//
//        out.println();
//    }
//
//    public static void printBoard(PrintStream out, RemoteGameState state, String localPlayer) {
//        clearScreen(out);
//
//        if (!state.isStarted()) {
//            out.println("Waiting for game to start...");
//            return;
//        }
//
//        out.println(AnsiColors.BOLD_WHITE + "SKIP-BO ONLINE" + AnsiColors.RESET);
//        out.println();
//
//        // Board first
//        printOtherPlayers(out, state, localPlayer);
//
//        out.println(AnsiColors.divider(DIVIDER_WIDTH));
//
//        printBuildingPiles(out, state);
//
//        out.println(AnsiColors.divider(DIVIDER_WIDTH));
//
//        printCurrentPlayer(out, state, localPlayer);
//
//        printScores(out, state);
//
//        // Turn info at the bottom (ONLY ONCE)
//        out.println();
//        String currentTurn = state.getCurrentTurn();
//        if (currentTurn != null && !currentTurn.isBlank()) {
//            String label = currentTurn.equals(localPlayer) ? "You" : currentTurn;
//            out.println("Turn: " + label);
//        }
//
//        String statusLine = state.isYourTurn() ? "Your turn." : statusForTurn(currentTurn);
//        if (statusLine != null) {
//            out.println("State: " + statusLine);
//        }
//
//        String lastMove = state.getLastMove();
//        if (lastMove != null) {
//            out.println("Last move: " + lastMove);
//        }
//
//        String lastEvent = state.getLastEvent();
//        if (lastEvent != null
//                && (lastMove == null || !lastEvent.equals(lastMove))
//                && (statusLine == null || !lastEvent.equals(statusLine))) {
//            out.println("Info: " + lastEvent);
//        }
//
//        out.println();
//    }
//
//
//    private static void clearScreen(PrintStream out) {
//        // ANSI escape code to clear screen and move cursor to top
//        out.print("\033[2J\033[H");
//        out.flush();
//    }
//
//    private static void printOtherPlayers(PrintStream out, Game game, Player currentPlayer) {
//        for (Player player : game.getPlayers()) {
//            if (player == currentPlayer) {
//                continue; // Skip current player, they'll be shown in their own section
//            }
//
//            out.print(AnsiColors.BOLD_WHITE + "Player (" + player.getName() + ")" + AnsiColors.RESET);
//            out.println();
//
//            // Stock Pile - always show with green borderA
//
//            StockPile stock = player.getStockPile();
//            Card stockTop = stock.peekTopCard();
//            String prefix = "  Stock Pile: ";
//            out.print(prefix);
//
//            String[] cardLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();
//
//            out.println(cardLines[0]);
//
//            indent(out, prefix);
//            out.print(cardLines[1]);
//            out.println(" Stock: " + stock.size());
//
//            indent(out, prefix);
//            out.println(cardLines[2]);
//
//
//            // Discard Piles
//
//            String[][] discardCardLines = new String[player.SIZE][];
//            for (int d = 1; d <= player.SIZE; d++) {
//                DiscardPile dp = player.getDiscardPile(d);
//                Card top = dp.peekTopCard();
//                if (top != null) {
//                    discardCardLines[d - 1] = renderCardLines(top);
//                } else {
//                    discardCardLines[d - 1] = renderEmptyCardLines();
//                }
//                String idx = String.valueOf(d);
//                discardCardLines[d - 1][0] = discardCardLines[d - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
//            }
//            // Print discard piles side by side
//            out.println("  Discard Piles:");
//            for (int line = 0; line < 3; line++) {
//                out.print("                 ");
//                for (int d = 0; d < player.SIZE; d++) {
//                    out.print(discardCardLines[d][line] + " ");
//                }
//                out.println();
//            }
//            out.println();
//        }
//    }
//
//    private static void printBuildingPiles(PrintStream out, Game game) {
//        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
//        out.println();
//
//        // Draw Pile
//        int drawPileSize = game.getBoard().getDrawPile().size();
//        String prefix = "Draw: ";
//        out.print(prefix);
//
//        String[] drawLines = (drawPileSize > 0) ? renderDrawPileLines() : renderEmptyCardLines();
//
//        out.println(drawLines[0]);                 // first line right after "Draw: "
//        out.println(" ".repeat(prefix.length()) + drawLines[1]); // indent second line
//        out.println(" ".repeat(prefix.length()) + drawLines[2]); // indent third line
//        out.println();
//
//        // Building Piles - labels
//        out.print("     ");
//        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
//            out.print((i + 1) + "       "); // Align with card width (5 chars + 3 spaces)
//        }
//        out.println();
//
//        // Building Piles - cards (multi-line)
//        String[][] buildCardLines = new String[Board.BUILD_PILE_COUNT][];
//        for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
//            BuildPile pile = game.getBuildPile(i);
//            Card top = pile.peekTopCard();
//            if (top != null) {
//                buildCardLines[i] = renderCardLines(top);
//            } else {
//                buildCardLines[i] = renderEmptyCardLines();
//            }
//        }
//        // Print with spacing
//        for (int line = 0; line < 3; line++) {
//            out.print("     ");
//            for (int i = 0; i < Board.BUILD_PILE_COUNT; i++) {
//                out.print(buildCardLines[i][line] + "   ");
//            }
//            out.println();
//        }
//    }
//
//    private static void printCurrentPlayer(PrintStream out, Player currentPlayer) {
//        out.print(AnsiColors.BOLD_WHITE + "You (" + currentPlayer.getName() + ")" + AnsiColors.RESET);
//        out.println();
//
//        // Stock Pile - always show with green border
//        StockPile stock = currentPlayer.getStockPile();
//        Card stockTop = stock.peekTopCard();
//
//        String prefix = "  Stock Pile: ";
//        out.print(prefix);
//
//        String[] cardLines = (stockTop != null) ? renderStockCardLines(stockTop) : renderEmptyCardLines();
//
//        out.println(cardLines[0]);
//
//        indent(out, prefix);
//        out.print(cardLines[1]);
//        out.println(" Stock: " + stock.size());
//
//        indent(out, prefix);
//        out.println(cardLines[2]);
//
//
//        // Discard Piles
//
//        String[][] discardCardLines = new String[currentPlayer.SIZE][];
//        for (int d = 1; d <= currentPlayer.SIZE; d++) {
//            DiscardPile dp = currentPlayer.getDiscardPile(d);
//            Card top = dp.peekTopCard();
//            if (top != null) {
//                discardCardLines[d - 1] = renderCardLines(top);
//            } else {
//                discardCardLines[d - 1] = renderEmptyCardLines();
//            }
//            String idx = String.valueOf(d);
//            discardCardLines[d - 1][0] = discardCardLines[d - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
//        }
//        // Print discard piles side by side
//        out.println("  Discard Piles:");
//        for (int line = 0; line < 3; line++) {
//            out.print("                 ");
//            for (int d = 0; d < currentPlayer.SIZE; d++) {
//                out.print(discardCardLines[d][line] + " ");
//            }
//            out.println();
//        }
//
//        // Hand
//        out.println();
//        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);
//        Hand hand = currentPlayer.getHand();
//        if (hand.isEmpty()) {
//            out.println("  (empty)");
//        } else {
//            // Print cards using multi-line rendering + put index into the top border line
//            String[][] cardLinesss = new String[hand.size()][];
//
//            for (int i = 1; i <= hand.size(); i++) {
//                Card card = hand.getCard(i);
//                cardLinesss[i - 1] = renderCardLines(card);
//
//                String idx = String.valueOf(i);
//                cardLinesss[i - 1][0] = cardLinesss[i - 1][0].replace("┌───┐", "┌─" + idx + "─┐");
//            }
//
//            printCardsSideBySide(out, cardLinesss);
//        }
//    }
//
//    private static void printOtherPlayers(PrintStream out, RemoteGameState state, String localPlayer) {
//        java.util.List<String[]> blocks = new java.util.ArrayList<>();
//
//        for (String name : state.getPlayers()) {
//            if (name.equals(localPlayer)) continue;
//            RemoteGameState.PlayerView view = state.getPlayerView(name);
//            if (view == null) continue;
//
//            blocks.add(buildOtherPlayerBlock(view));
//        }
//
//        // Tune maxCols depending on typical terminal width.
//        // 3 is a safe default; with 5–6 players it will wrap to 2 rows.
//        printBlocksWrapped(out, blocks, 3, "   " + AnsiColors.WHITE + "│" + AnsiColors.RESET + "   ");
//    }
//
//
//
//    private static void printBuildingPiles(PrintStream out, RemoteGameState state) {
//        out.println(AnsiColors.BOLD_WHITE + "BUILDING PILES" + AnsiColors.RESET);
//        out.println();
//
//        String prefix = "Draw: ";
//        out.print(prefix);
//
//        String[] drawLines = renderDrawPileLines();
//
//        out.println(drawLines[0]);
//        indent(out, prefix);
//        out.println(drawLines[1]);
//        indent(out, prefix);
//        out.println(drawLines[2]);
//        out.println();
//
//        out.print("     ");
//        for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
//            out.print((i + 1) + "       ");
//        }
//        out.println();
//
//        RemoteGameState.BuildPileView[] piles = state.getBuildPiles();
//        String[][] buildCardLines = new String[RemoteGameState.BUILD_PILES][];
//        for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
//            buildCardLines[i] = renderTokenLines(piles[i].topToken, null);
//        }
//        for (int line = 0; line < 3; line++) {
//            out.print("     ");
//            for (int i = 0; i < RemoteGameState.BUILD_PILES; i++) {
//                out.print(buildCardLines[i][line] + "   ");
//            }
//            out.println();
//        }
//    }
//
//    private static void printCurrentPlayer(PrintStream out, RemoteGameState state, String localPlayer) {
//        RemoteGameState.PlayerView view = state.getPlayerView(localPlayer);
//        if (view == null) {
//            out.println("You (" + localPlayer + ")");
//            return;
//        }
//        out.print(AnsiColors.BOLD_WHITE + "You (" + view.name + ")" + AnsiColors.RESET);
//        out.println();
//
//        String prefix = "  Stock Pile: ";
//        out.print(prefix);
//        String[] stockLines = renderRemoteStockLines(view);
//
//        out.println(stockLines[0]);
//
//        indent(out, prefix);
//        out.print(stockLines[1]);
//        out.println(" Stock: " + formatCount(view.stockCount));
//
//        indent(out, prefix);
//        out.println(stockLines[2]);
//
//        String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
//        for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
//            discardCardLines[d] = renderTokenLines(view.discardTops[d], null);
//            String idx = String.valueOf(d + 1);
//            discardCardLines[d][0] = discardCardLines[d][0].replace("┌───┐", "┌─" + idx + "─┐");
//        }
//        out.println("  Discard Piles:");
//        for (int line = 0; line < 3; line++) {
//            out.print("                 ");
//            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
//                out.print(discardCardLines[d][line] + " ");
//            }
//            out.println();
//        }
//
//        out.println();
//        out.println(AnsiColors.BOLD_WHITE + "Your Hand:" + AnsiColors.RESET);
//        java.util.List<String> handSnapshot = state.getHand();
//        if (handSnapshot.isEmpty()) {
//            out.println("  (empty)");
//        } else {
//            String[][] cardLines = new String[handSnapshot.size()][];
//
//            for (int i = 0; i < handSnapshot.size(); i++) {
//                String token = handSnapshot.get(i);
//                cardLines[i] = renderTokenLines(token, null);
//
//                String idx = String.valueOf(i + 1);
//                cardLines[i][0] = cardLines[i][0].replace("┌───┐", "┌─" + idx + "─┐");
//            }
//
//            printCardsSideBySide(out, cardLines);
//        }
//    }
//
//    private static void printScores(PrintStream out, RemoteGameState state) {
//        if (state.getPlayers().isEmpty()) {
//            return;
//        }
//        StringBuilder sb = new StringBuilder("Scores:");
//        String separator = "  ";
//        for (String name : state.getPlayers()) {
//            RemoteGameState.PlayerView view = state.getPlayerView(name);
//            int score = view != null && view.score != null ? view.score : 0;
//            if (sb.length() > "Scores:".length()) {
//                sb.append(separator);
//            } else {
//                sb.append(' ');
//            }
//            sb.append(name).append('.').append(score);
//        }
//        out.println();
//        out.println(sb.toString());
//    }
//
//    /**
//     * Render a stock card with green border (for stock piles)
//     * Returns array of 3 lines for proper multi-line display
//     */
//    private static String[] renderStockCardLines(Card card) {
//        if (card == null) {
//            return renderEmptyCardLines();
//        }
//
//        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
//        return renderCardLines(cardValue, AnsiColors.GREEN);
//    }
//
//    /**
//     * Render a card as a colored box with the card value inside
//     * Returns array of 3 lines for proper multi-line display
//     */
//    private static String[] renderCardLines(Card card) {
//        if (card == null) {
//            return renderEmptyCardLines();
//        }
//
//        String colorCode = card.isWild()
//                ? AnsiColors.MAGENTA
//                : AnsiColors.getCardColor(card.getCardColor());
//
//        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
//        return renderCardLines(cardValue, colorCode);
//    }
//
//    private static String[] renderCardLines(String value, String colorCode) {
//        if (value == null) {
//            return renderEmptyCardLines();
//        }
//
//        String[] lines = new String[3];
//        int width = 5;
//
//        lines[0] = colorCode +
//                AnsiColors.BOX_TOP_LEFT +
//                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
//                AnsiColors.BOX_TOP_RIGHT +
//                AnsiColors.RESET;
//
//        int padding = (width - 2 - value.length()) / 2;
//        String spacesBefore = " ".repeat(Math.max(0, padding));
//        String spacesAfter = " ".repeat(Math.max(0, width - 2 - padding - value.length()));
//        lines[1] = colorCode + AnsiColors.BOX_VERTICAL +
//                spacesBefore +
//                colorCode + value +
//                spacesAfter +
//                AnsiColors.BOX_VERTICAL +
//                AnsiColors.RESET;
//
//        lines[2] = colorCode +
//                AnsiColors.BOX_BOTTOM_LEFT +
//                AnsiColors.BOX_HORIZONTAL.repeat(width - 2) +
//                AnsiColors.BOX_BOTTOM_RIGHT +
//                AnsiColors.RESET;
//
//        return lines;
//    }
//
//    private static String[] renderTokenLines(String token, String colorOverride) {
//        if (token == null || token.equals("X")) {
//            return renderEmptyCardLines();
//        }
//        String value = displayToken(token);
//        String color = colorOverride != null ? colorOverride : colorForToken(token);
//        return renderCardLines(value, color);
//    }
//
//    private static String[] renderRemoteStockLines(RemoteGameState.PlayerView view) {
//        String token = view.stockTop;
//        if ((token == null || token.equals("X")) && view.stockCount != null && view.stockCount > 0) {
//            return renderCardLines("??", AnsiColors.GREEN);
//        }
//        return renderTokenLines(token, AnsiColors.GREEN);
//    }
//
//    private static String displayToken(String token) {
//        String value = token.trim().toUpperCase();
//        if (value.startsWith("SB")) {
//            String suffix = value.substring(2);
//            if (!suffix.isEmpty()) {
//                return suffix;
//            }
//            return "SB";
//        }
//        return value;
//    }
//
//    private static String colorForToken(String token) {
//        String value = token.trim().toUpperCase();
//        if (value.equals("??")) {
//            return AnsiColors.WHITE;
//        }
//        if (value.startsWith("SB")) {
//            return AnsiColors.MAGENTA;
//        }
//        try {
//            int number = Integer.parseInt(value);
//            if (number <= 3) {
//                return AnsiColors.RED;
//            } else if (number <= 6) {
//                return AnsiColors.GREEN;
//            } else if (number <= 9) {
//                return AnsiColors.BLUE;
//            } else {
//                return AnsiColors.YELLOW;
//            }
//        } catch (NumberFormatException e) {
//            return AnsiColors.WHITE;
//        }
//    }
//
//    private static String statusForTurn(String currentTurn) {
//        if (currentTurn == null || currentTurn.isBlank()) {
//            return "Waiting for turn.";
//        }
//        return "Waiting for " + currentTurn + ".";
//    }
//
//    /**
//     * Render a card inline (compact single-line for simple cases)
//     */
//    private static String renderCard(Card card) {
//        if (card == null) {
//            return renderEmptyCard();
//        }
//
//        String colorCode = card.isWild()
//                ? AnsiColors.MAGENTA
//                : AnsiColors.getCardColor(card.getCardColor());
//
//        String cardValue = card.isWild() ? "SB" : String.valueOf(card.getCardNumber());
//
//        // Compact single-line: [SB] or [ 5] with colored brackets
//        return colorCode + "[" +
//                String.format("%-2s", cardValue) +
//                "]" + AnsiColors.RESET;
//    }
//
//    /**
//     * Render an empty card slot (single line)
//     */
//    private static String renderEmptyCard() {
//        return AnsiColors.WHITE + "[ ]" + AnsiColors.RESET;
//    }
//
//    /**
//     * Render empty card lines (multi-line)
//     */
//    private static String[] renderEmptyCardLines() {
//        String[] lines = new String[3];
//        String white = AnsiColors.WHITE;
//        String reset = AnsiColors.RESET;
//        lines[0] = white + "┌───┐" + reset;
//        lines[1] = white + "│   │" + reset;
//        lines[2] = white + "└───┘" + reset;
//        return lines;
//    }
//
//    /**
//     * Render the draw pile (showing a stack pattern) - multi-line
//     */
//    private static String[] renderDrawPileLines() {
//        String[] lines = new String[3];
//        String white = AnsiColors.WHITE;
//        String reset = AnsiColors.RESET;
//        lines[0] = white + "┌───┐" + reset;
//        lines[1] = white + "│###│" + reset;
//        lines[2] = white + "└───┘" + reset;
//        return lines;
//    }
//
//    /**
//     * Render the draw pile (single line version)
//     */
//    private static String renderDrawPile() {
//        return AnsiColors.WHITE + "[#]" + AnsiColors.RESET;
//    }
//
//    /**
//     * Print multiple cards side by side using their line arrays
//     */
//    private static void printCardsSideBySide(PrintStream out, String[][] cardArrays) {
//        int maxLines = 3;
//        for (int line = 0; line < maxLines; line++) {
//            for (String[] cardLines : cardArrays) {
//                if (cardLines == null) {
//                    out.print("     ");
//                } else if (line < cardLines.length) {
//                    out.print(cardLines[line] + " ");
//                } else {
//                    out.print("     "); // 5 spaces for empty line
//                }
//            }
//            out.println();
//        }
//    }
//    private static String indentToAfter(String prefix) {
//        // +1 because you usually print a space after the label
//        return " ".repeat(prefix.length());
//    }
//
//    private static void indent(PrintStream out, String prefix) {
//        out.print(" ".repeat(prefix.length()));
//    }
//
//    private static String formatCount(Integer count) {
//        return count == null ? "?" : count.toString();
//    }
//    //commit issue
//
//    // --- Horizontal block rendering helpers ---
//
//    private static void printBlocksWrapped(PrintStream out,
//                                           java.util.List<String[]> blocks,
//                                           int maxCols,
//                                           String separator) {
//        if (blocks == null || blocks.isEmpty()) return;
//        maxCols = Math.max(1, maxCols);
//        separator = (separator == null) ? "   |   " : separator;
//
//        for (int start = 0; start < blocks.size(); start += maxCols) {
//            int end = Math.min(start + maxCols, blocks.size());
//            java.util.List<String[]> row = blocks.subList(start, end);
//
//            // Compute max height in this row
//            int maxHeight = 0;
//            for (String[] b : row) maxHeight = Math.max(maxHeight, b.length);
//
//            // Compute a fixed width per block in this row (visible width)
//            int blockWidth = 0;
//            for (String[] b : row) {
//                for (String line : b) blockWidth = Math.max(blockWidth, visibleLen(line));
//            }
//
//            // Normalize widths
//            java.util.List<String[]> normalized = new java.util.ArrayList<>();
//            for (String[] b : row) normalized.add(normalizeBlockWidth(b, blockWidth));
//
//            // Print row line-by-line
//            for (int line = 0; line < maxHeight; line++) {
//                StringBuilder sb = new StringBuilder();
//                for (int i = 0; i < normalized.size(); i++) {
//                    String[] block = normalized.get(i);
//                    String part = (line < block.length) ? block[line] : " ".repeat(blockWidth);
//                    sb.append(part);
//
//                    if (i < normalized.size() - 1) sb.append(separator);
//                }
//                out.println(sb.toString().stripTrailing());
//            }
//
//            // Extra blank line between rows of players
//            out.println();
//        }
//    }
//
//
//
//
//    private static String[] buildOtherPlayerBlock(RemoteGameState.PlayerView view) {
//        java.util.List<String> lines = new java.util.ArrayList<>();
//
//        lines.add(AnsiColors.BOLD_WHITE + "Player (" + view.name + ")" + AnsiColors.RESET);
//
//        // Stock pile
//        String prefix = "  Stock Pile: ";
//        String[] stockLines = renderRemoteStockLines(view);
//
//        lines.add(prefix + stockLines[0]);
//        lines.add(indentToAfter(prefix) + stockLines[1] + " Stock: " + formatCount(view.stockCount));
//        lines.add(indentToAfter(prefix) + stockLines[2]);
//
//        // Discard piles (3 lines)
//        lines.add("  Discard Piles:");
//        String[][] discardCardLines = new String[RemoteGameState.DISCARD_PILES][];
//        for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
//            discardCardLines[d] = renderTokenLines(view.discardTops[d], null);
//            String idx = String.valueOf(d + 1);
//            discardCardLines[d][0] = discardCardLines[d][0].replace("┌───┐", "┌─" + idx + "─┐");
//        }
//        for (int line = 0; line < 3; line++) {
//            StringBuilder sb = new StringBuilder("                 ");
//            for (int d = 0; d < RemoteGameState.DISCARD_PILES; d++) {
//                sb.append(discardCardLines[d][line]).append(" ");
//            }
//            lines.add(sb.toString().stripTrailing());
//        }
//
//        return lines.toArray(new String[0]);
//    }
//
//    // Matches ANSI escape sequences like \u001B[...m
//    private static final java.util.regex.Pattern ANSI_PATTERN =
//            java.util.regex.Pattern.compile("\u001B\\[[;\\d]*m");
//
//    private static String stripAnsi(String s) {
//        if (s == null) return "";
//        return ANSI_PATTERN.matcher(s).replaceAll("");
//    }
//
//    private static int visibleLen(String s) {
//        return stripAnsi(s).length();
//    }
//
//    private static String padRightVisible(String s, int width) {
//        int len = visibleLen(s);
//        if (len >= width) return s;
//        return s + " ".repeat(width - len);
//    }
//
//    private static String[] normalizeBlockWidth(String[] block, int width) {
//        String[] out = new String[block.length];
//        for (int i = 0; i < block.length; i++) {
//            out[i] = padRightVisible(block[i], width);
//        }
//        return out;
//    }
//
//
//
//}

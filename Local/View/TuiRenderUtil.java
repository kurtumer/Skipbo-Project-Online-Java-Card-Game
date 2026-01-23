package Local.View;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static java.io.File.separator;

public final class TuiRenderUtil {
    private TuiRenderUtil() { } // prevents instantiation [web:434]

    public static void clearScreen(PrintStream out) {
        out.print("\033[2J\033[H");
        out.flush();
    }

    public static String[] renderEmptyCardLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│   │" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;
    }
    public static String[] renderDrawPileLines() {
        String[] lines = new String[3];
        String white = AnsiColors.WHITE;
        String reset = AnsiColors.RESET;
        lines[0] = white + "┌───┐" + reset;
        lines[1] = white + "│###│" + reset;
        lines[2] = white + "└───┘" + reset;
        return lines;

    }
    public static String[] renderCardLines(String value, String colorCode) {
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

    public static String[] renderTokenLines(String token, String colorOverride) {
        if (token == null || token.equals("X")) {
            return renderEmptyCardLines();
        }
        String value = displayToken(token);
        String color = (colorOverride != null) ? colorOverride : colorForToken(token);
        return renderCardLines(value, color);
    }
    public static String displayToken(String token) {
        String value = token.trim().toUpperCase();
        if (value.startsWith("SB")) {
            String suffix = value.substring(2);
            if (!suffix.isEmpty()) {
                return suffix;  // e.g. "SB3" displayed as "3"
            }
            return "SB";
        }
        return value;
    }
    public static String colorForToken(String token) {
        String value = token.trim().toUpperCase();

        if (value.equals("??")) {
            return AnsiColors.WHITE;
        }
        if (value.startsWith("SB")) {
            return AnsiColors.MAGENTA;
        }

        try {
            int number = Integer.parseInt(value);
            if (number <= 3) {
                return AnsiColors.RED;
            } else if (number <= 6) {
                return AnsiColors.GREEN;
            } else if (number <= 9) {
                return AnsiColors.BLUE;
            } else {
                return AnsiColors.YELLOW;
            }
        } catch (NumberFormatException e) {
            return AnsiColors.WHITE;
        }
    }

    public static void printCardsSideBySide(PrintStream out, String[][] cardArrays) {
        int maxLines = 3;
        for (int line = 0; line < maxLines; line++) {
            for (String[] cardLines : cardArrays) {
                if (cardLines == null) {
                    out.print("     ");
                } else if (line < cardLines.length) {
                    out.print(cardLines[line] + " ");
                } else {
                    out.print("     ");
                }
            }
            out.println();
        }
    }
    public static void indent(PrintStream out, String prefix) {
        out.print(" ".repeat(prefix == null ? 0 : prefix.length()));
    }
    public static String indentToAfter(String prefix) {
        return " ".repeat(prefix == null ? 0 : prefix.length());
    }

    public static void printBlocksWrapped(PrintStream out, java.util.List<String[]> blocks, int maxCols, String separator) {
        if (blocks == null || blocks.isEmpty()) return;

        maxCols = Math.max(1, maxCols);
        separator = (separator == null) ? "   |   " : separator;

        for (int start = 0; start < blocks.size(); start += maxCols) {
            int end = Math.min(start + maxCols, blocks.size());
            List<String[]> row = blocks.subList(start, end);

            // max height in this row
            int maxHeight = 0;
            for (String[] b : row) maxHeight = Math.max(maxHeight, b.length);

            // max visible width for blocks in this row
            int blockWidth = 0;
            for (String[] b : row) {
                for (String line : b) blockWidth = Math.max(blockWidth, visibleLen(line));
            }

            // normalize widths
            List<String[]> normalized = new ArrayList<>();
            for (String[] b : row) normalized.add(normalizeBlockWidth(b, blockWidth));

            // print row line-by-line
            for (int line = 0; line < maxHeight; line++) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < normalized.size(); i++) {
                    String[] block = normalized.get(i);
                    String part = (line < block.length) ? block[line] : " ".repeat(blockWidth);
                    sb.append(part);
                    if (i < normalized.size() - 1) sb.append(separator);
                }
                out.println(sb.toString().stripTrailing());
            }
            out.println();
        }
    }

    // ANSI width helpers (public or private inside util)

    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[;\\d]*m");

    private static String stripAnsi(String s) {
        if (s == null) return "";
        return ANSI_PATTERN.matcher(s).replaceAll("");
    }

    private static int visibleLen(String s) {
        return stripAnsi(s).length();
    }

    private static String padRightVisible(String s, int width) {
        int len = visibleLen(s);
        if (len >= width) return s;
        return s + " ".repeat(width - len);
    }

    private static String[] normalizeBlockWidth(String[] block, int width) {
        String[] out = new String[block.length];
        for (int i = 0; i < block.length; i++) {
            out[i] = padRightVisible(block[i], width);
        }
        return out;
    }
}

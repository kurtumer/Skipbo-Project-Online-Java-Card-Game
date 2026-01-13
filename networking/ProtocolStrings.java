package networking;

import java.util.LinkedHashSet;
import java.util.Set;

public final class ProtocolStrings {
    private ProtocolStrings() {
    }

    public static String hello(String name, String features) {
        return "HELLO~" + name + "~" + normalizeFeatures(features);
    }

    public static String game(int players) {
        return "GAME~" + players;
    }

    public static String play(String from, String to) {
        return "PLAY~" + from + "~" + to;
    }

    public static String end() {
        return "END";
    }

    public static String table() {
        return "TABLE";
    }

    public static String hand() {
        return "HAND";
    }

    public static String normalizeFeatures(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        Set<Character> ordered = new LinkedHashSet<>();
        for (char c : raw.toUpperCase().toCharArray()) {
            if (c == 'C' || c == 'L' || c == 'M') {
                ordered.add(c);
            }
        }
        StringBuilder sb = new StringBuilder();
        if (ordered.contains('C')) {
            sb.append('C');
        }
        if (ordered.contains('L')) {
            sb.append('L');
        }
        if (ordered.contains('M')) {
            sb.append('M');
        }
        return sb.toString();
    }
}

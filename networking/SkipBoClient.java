package networking;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

public class SkipBoClient {
    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java networking.SkipBoClient <host> <port> <name> [players]");
            return;
        }

        String host = args[0];
        int port;
        String name = args[2];
        Integer players = null;

        try {
            port = Integer.parseInt(args[1]);
            if (args.length > 3) {
                players = Integer.parseInt(args[3]);
            }
        } catch (NumberFormatException e) {
            System.out.println("Port (and players) must be numbers.");
            return;
        }

        try (ClientConnection connection = new ClientConnection(host, port)) {
            RemoteGameState state = new RemoteGameState(name);
            AtomicBoolean running = new AtomicBoolean(true);

            connection.send(ProtocolStrings.hello(name, ""));
            if (players != null) {
                connection.send(ProtocolStrings.game(players));
            }

            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = connection.readLine()) != null) {
                        RemoteGameState.Update update = state.applyMessage(line);
                        if (update.notice != null) {
                            System.out.println(update.notice);
                        }
                        if (update.shouldRender && state.isStarted()) {
                            AdvancedTuiView.printBoard(System.out, state, name);
                        }
                    }
                } catch (IOException ignored) {
                    // Connection closed.
                } finally {
                    running.set(false);
                }
            }, "server-reader");
            reader.setDaemon(true);
            reader.start();

            printHelp();
            Scanner scanner = new Scanner(System.in);
            while (running.get()) {
                if (!scanner.hasNextLine()) {
                    break;
                }
                String line = scanner.nextLine();
                if (line == null) {
                    break;
                }
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }

                String lower = line.toLowerCase(Locale.ROOT);
                if (lower.equals("quit") || lower.equals("exit")) {
                    break;
                }
                if (lower.equals("help")) {
                    printHelp();
                    continue;
                }
                if (lower.equals("table")) {
                    connection.send(ProtocolStrings.table());
                    continue;
                }
                if (lower.equals("hand")) {
                    connection.send(ProtocolStrings.hand());
                    continue;
                }
                if (lower.equals("end")) {
                    connection.send(ProtocolStrings.end());
                    continue;
                }
                if (lower.startsWith("game")) {
                    Integer count = parseGameCount(lower);
                    if (count != null) {
                        connection.send(ProtocolStrings.game(count));
                    }
                    continue;
                }

                if (!state.isStarted()) {
                    System.out.println("Game has not started yet.");
                    continue;
                }
                if (!state.isYourTurn()) {
                    System.out.println("Not your turn.");
                    continue;
                }

                if (!handleMove(connection, state, line, name)) {
                    System.out.println("Invalid command. Type 'help' for options.");
                }
            }
        } catch (IOException e) {
            System.out.println("Connection error: " + e.getMessage());
        }
    }

    private static boolean handleMove(ClientConnection connection, RemoteGameState state, String line, String localName) {
        String[] parts = line.trim().toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length == 0) {
            return false;
        }

        if (parts[0].equals("s") || parts[0].equals("stock")) {
            if (parts.length < 2) {
                return false;
            }
            Integer buildIdx = parseIndex(parts[1], 1, RemoteGameState.BUILD_PILES);
            if (buildIdx == null) {
                return false;
            }
            String from = "S";
            String to = "B." + (buildIdx - 1);
            connection.send(ProtocolStrings.play(from, to));
            return true;
        }

        if (parts[0].equals("h") || parts[0].equals("hand")) {
            if (parts.length < 3) {
                return false;
            }
            List<String> hand = state.getHand();
            Integer handIdx = parseIndex(parts[1], 1, hand.size());
            if (handIdx == null) {
                return false;
            }
            String cardValue = hand.get(handIdx - 1);
            String from = "H." + cardValue;

            if (parts[2].equals("b") || parts[2].equals("build")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer buildIdx = parseIndex(parts[3], 1, RemoteGameState.BUILD_PILES);
                if (buildIdx == null) {
                    return false;
                }
                String to = "B." + (buildIdx - 1);
                connection.send(ProtocolStrings.play(from, to));
                return true;
            }

            if (parts[2].equals("d") || parts[2].equals("discard")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer discardIdx = parseIndex(parts[3], 1, RemoteGameState.DISCARD_PILES);
                if (discardIdx == null) {
                    return false;
                }
                String to = "D." + (discardIdx - 1);
                connection.send(ProtocolStrings.play(from, to));
                connection.send(ProtocolStrings.end());
                state.setLocalEvent("Turn ended. Waiting for next player.");
                if (state.isStarted()) {
                    AdvancedTuiView.printBoard(System.out, state, localName);
                }
                return true;
            }
        }

        if (parts[0].equals("d") || parts[0].equals("discard")) {
            if (parts.length < 3) {
                return false;
            }
            Integer discardIdx = parseIndex(parts[1], 1, RemoteGameState.DISCARD_PILES);
            if (discardIdx == null) {
                return false;
            }
            if (parts[2].equals("b") || parts[2].equals("build")) {
                if (parts.length < 4) {
                    return false;
                }
                Integer buildIdx = parseIndex(parts[3], 1, RemoteGameState.BUILD_PILES);
                if (buildIdx == null) {
                    return false;
                }
                String from = "D." + (discardIdx - 1);
                String to = "B." + (buildIdx - 1);
                connection.send(ProtocolStrings.play(from, to));
                return true;
            }
        }

        return false;
    }

    private static Integer parseIndex(String token, int min, int max) {
        try {
            int value = Integer.parseInt(token);
            if (value < min || value > max) {
                System.out.printf("Index must be between %d and %d.%n", min, max);
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            System.out.println("Not a number: " + token);
            return null;
        }
    }

    private static Integer parseGameCount(String input) {
        String[] parts = input.split("\\s+");
        if (parts.length < 2) {
            System.out.println("Usage: game <players>");
            return null;
        }
        try {
            int count = Integer.parseInt(parts[1]);
            if (count < 2 || count > 6) {
                System.out.println("Players must be between 2 and 6.");
                return null;
            }
            return count;
        } catch (NumberFormatException e) {
            System.out.println("Players must be a number.");
            return null;
        }
    }

    private static void printHelp() {
        System.out.println("Commands:");
        System.out.println("  s <build#>      - play stock top to build pile (1-4)");
        System.out.println("  h <idx> b <#>   - play hand card to build");
        System.out.println("  h <idx> d <#>   - discard hand card to a discard pile (1-4) and end turn");
        System.out.println("  d <idx> b <#>   - play top of discard pile to build");
        System.out.println("  table           - request table state from server");
        System.out.println("  hand            - refresh your hand");
        System.out.println("  game <players>  - request a game (2-6 players)");
        System.out.println("  help            - show this help");
        System.out.println("  quit            - exit client");
    }
}

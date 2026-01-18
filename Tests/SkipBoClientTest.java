package Tests;

import networking.ClientConnection;
import networking.RemoteGameState;
import networking.SkipBoClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import protocol.ProtocolException;
import protocol.client.End;
import protocol.client.Game;
import protocol.client.Hand;
import protocol.client.Hello;
import protocol.client.Play;
import protocol.client.Table;
import protocol.common.Card;
import protocol.common.Feature;
import protocol.common.position.HandPosition;
import protocol.common.position.NumberedPilePosition;
import protocol.common.position.StockPilePosition;

import java.io.*;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class SkipBoClientTest {

    private ExecutorService exec;

    @AfterEach
    void tearDown() {
        if (exec != null) exec.shutdownNow();
    }


    private static Object invokeStatic(Class<?> clazz, String name, Class<?>[] types, Object[] args) {
        try {
            Method m = clazz.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (Exception e) {
            throw new RuntimeException("Reflection invoke failed: " + name, e);
        }
    }


    private static class ServerHarness implements Closeable {
        final ServerSocket serverSocket;
        final ExecutorService acceptExec;
        Socket serverSide;
        BufferedReader in;
        PrintWriter out;

        ServerHarness() throws IOException {
            this.serverSocket = new ServerSocket(0);
            this.acceptExec = Executors.newSingleThreadExecutor();
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        Future<?> acceptFuture;

        void beginAccept() {
            acceptFuture = acceptExec.submit(() -> {
                try {
                    serverSide = serverSocket.accept();
                    in = new BufferedReader(new InputStreamReader(serverSide.getInputStream(), StandardCharsets.UTF_8));
                    out = new PrintWriter(new BufferedWriter(
                            new OutputStreamWriter(serverSide.getOutputStream(), StandardCharsets.UTF_8)
                    ), true);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }

        void awaitAccepted(long timeoutMs) throws Exception {
            if (acceptFuture == null) {
                throw new IllegalStateException("beginAccept() must be called first");
            }
            acceptFuture.get(timeoutMs, TimeUnit.MILLISECONDS);
        }


        String readLine(long timeoutMs) throws Exception {
            ExecutorService single = Executors.newSingleThreadExecutor();
            try {
                Future<String> f = single.submit(() -> in.readLine());
                return f.get(timeoutMs, TimeUnit.MILLISECONDS);
            } finally {
                single.shutdownNow();
            }
        }

        @Override
        public void close() {
            try { if (serverSide != null) serverSide.close(); } catch (IOException ignored) {}
            try { serverSocket.close(); } catch (IOException ignored) {}
            acceptExec.shutdownNow();
        }
    }


    @Test
    void parseFeatures_blankOrNull_returnsEmpty() {
        Feature[] a = (Feature[]) invokeStatic(SkipBoClient.class, "parseFeatures",
                new Class<?>[]{String.class}, new Object[]{null});
        Feature[] b = (Feature[]) invokeStatic(SkipBoClient.class, "parseFeatures",
                new Class<?>[]{String.class}, new Object[]{""});
        Feature[] c = (Feature[]) invokeStatic(SkipBoClient.class, "parseFeatures",
                new Class<?>[]{String.class}, new Object[]{"   "});

        assertEquals(0, a.length);
        assertEquals(0, b.length);
        assertEquals(0, c.length);
    }

    @Test
    void parseFeatures_deduplicatesAndRecognizesLetters() {
        Feature[] f = (Feature[]) invokeStatic(SkipBoClient.class, "parseFeatures",
                new Class<?>[]{String.class}, new Object[]{"cClLmMxxx"});

        List<Feature> list = List.of(f);
        assertTrue(list.contains(Feature.CHAT));
        assertTrue(list.contains(Feature.LOBBY));
        assertTrue(list.contains(Feature.MASTER));
        assertEquals(3, f.length);
    }

    @Test
    void parseCardToken_cases() throws Exception {
        assertNull(invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{null}));
        assertNull(invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"   "}));
        assertNull(invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"X"}));

        Card wild = (Card) invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"SB"});
        assertNotNull(wild);


        Card five = (Card) invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"5"});
        assertNotNull(five);

        assertNull(invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"NOPE"}));

        Object invalid = invokeStatic(SkipBoClient.class, "parseCardToken",
                new Class<?>[]{String.class}, new Object[]{"0"});
        assertNull(invalid);
    }

    @Test
    void parseIndex_valid_outOfRange_notNumber() {
        Integer ok = (Integer) invokeStatic(SkipBoClient.class, "parseIndex",
                new Class<?>[]{String.class, int.class, int.class}, new Object[]{"2", 1, 4});
        assertEquals(2, ok);

        Integer out = (Integer) invokeStatic(SkipBoClient.class, "parseIndex",
                new Class<?>[]{String.class, int.class, int.class}, new Object[]{"9", 1, 4});
        assertNull(out);

        Integer nan = (Integer) invokeStatic(SkipBoClient.class, "parseIndex",
                new Class<?>[]{String.class, int.class, int.class}, new Object[]{"x", 1, 4});
        assertNull(nan);
    }

    @Test
    void parseGameCount_cases() {
        assertNull(invokeStatic(SkipBoClient.class, "parseGameCount",
                new Class<?>[]{String.class}, new Object[]{"game"}));
        assertNull(invokeStatic(SkipBoClient.class, "parseGameCount",
                new Class<?>[]{String.class}, new Object[]{"game x"}));
        assertNull(invokeStatic(SkipBoClient.class, "parseGameCount",
                new Class<?>[]{String.class}, new Object[]{"game 1"}));
        assertNull(invokeStatic(SkipBoClient.class, "parseGameCount",
                new Class<?>[]{String.class}, new Object[]{"game 7"}));

        Integer ok = (Integer) invokeStatic(SkipBoClient.class, "parseGameCount",
                new Class<?>[]{String.class}, new Object[]{"game 3"});
        assertEquals(3, ok);
    }

    @Test
    void protocolBuilders_matchProtocolImplementations() throws ProtocolException {
        Feature[] features = new Feature[]{Feature.CHAT};

        String hello = (String) invokeStatic(SkipBoClient.class, "hello",
                new Class<?>[]{String.class, Feature[].class}, new Object[]{"Alice", features});
        assertEquals(new Hello("Alice", features).transformToProtocolString(), hello);

        String game = (String) invokeStatic(SkipBoClient.class, "game",
                new Class<?>[]{int.class}, new Object[]{2});
        assertEquals(new Game(2).transformToProtocolString(), game);

        String table = (String) invokeStatic(SkipBoClient.class, "table",
                new Class<?>[]{}, new Object[]{});
        assertEquals(new Table().transformToProtocolString(), table);

        String hand = (String) invokeStatic(SkipBoClient.class, "hand",
                new Class<?>[]{}, new Object[]{});
        assertEquals(new Hand().transformToProtocolString(), hand);

        String end = (String) invokeStatic(SkipBoClient.class, "end",
                new Class<?>[]{}, new Object[]{});
        assertEquals(new End().transformToProtocolString(), end);

        String play = (String) invokeStatic(SkipBoClient.class, "play",
                new Class<?>[]{protocol.common.position.Position.class, protocol.common.position.Position.class},
                new Object[]{new StockPilePosition(), new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)});
        assertEquals(new Play(new StockPilePosition(),
                new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)).transformToProtocolString(), play);
    }


    @Test
    void handleMove_stock_valid_sendsPlay() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);

                RemoteGameState state = new RemoteGameState("Alice");

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "s 1", "Alice"});

                assertTrue(ok);

                String line = server.readLine(1000);
                assertEquals(new Play(
                        new StockPilePosition(),
                        new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)
                ).transformToProtocolString(), line);
            }
        }
    }

    @Test
    void handleMove_stock_missingArg_returnsFalse_andSendsNothing() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);
                RemoteGameState state = new RemoteGameState("Alice");

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "s", "Alice"});

                assertFalse(ok);
                assertThrows(TimeoutException.class, () -> server.readLine(150));
            }
        }
    }

    @Test
    void handleMove_handToBuild_sendsPlay() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);
                RemoteGameState state = new RemoteGameState("Alice");

                String handMsg = new protocol.server.Hand(new String[]{"7"}).transformToProtocolString();
                state.applyMessage(handMsg);

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "h 1 b 1", "Alice"});

                assertTrue(ok);

                String line = server.readLine(1000);
                assertEquals(new Play(
                        new HandPosition(new Card(7)),
                        new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)
                ).transformToProtocolString(), line);
            }
        }
    }

    @Test
    void handleMove_handToDiscard_sendsPlayThenEnd() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);
                RemoteGameState state = new RemoteGameState("Alice");

                state.applyMessage(new protocol.server.Hand(new String[]{"7"}).transformToProtocolString());

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "h 1 d 1", "Alice"});

                assertTrue(ok);

                String playLine = server.readLine(1000);
                String endLine = server.readLine(1000);

                assertEquals(new Play(
                        new HandPosition(new Card(7)),
                        new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, 0)
                ).transformToProtocolString(), playLine);

                assertEquals(new End().transformToProtocolString(), endLine);
            }
        }
    }

    @Test
    void handleMove_discardToBuild_sendsPlay() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);
                RemoteGameState state = new RemoteGameState("Alice");

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "d 1 b 1", "Alice"});

                assertTrue(ok);

                String line = server.readLine(1000);
                assertEquals(new Play(
                        new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, 0),
                        new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 0)
                ).transformToProtocolString(), line);
            }
        }
    }

    @Test
    void handleMove_unknownCommand_returnsFalse() throws Exception {
        try (ServerHarness server = new ServerHarness()) {
            server.beginAccept();

            try (ClientConnection conn = new ClientConnection("127.0.0.1", server.port())) {
                server.awaitAccepted(1000);
                RemoteGameState state = new RemoteGameState("Alice");

                boolean ok = (Boolean) invokeStatic(SkipBoClient.class, "handleMove",
                        new Class<?>[]{ClientConnection.class, RemoteGameState.class, String.class, String.class},
                        new Object[]{conn, state, "nonsense", "Alice"});

                assertFalse(ok);
                assertThrows(TimeoutException.class, () -> server.readLine(150));
            }
        }
    }
}


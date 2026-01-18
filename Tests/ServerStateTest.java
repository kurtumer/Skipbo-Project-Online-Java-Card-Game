package Tests;

import networking.ClientHandler;
import networking.ServerState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import protocol.common.ErrorCode;
import protocol.common.Feature;

import java.io.*;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ServerStateTest {

    private ExecutorService exec;

    @AfterEach
    void tearDown() {
        if (exec != null) exec.shutdownNow();
    }


    private static class SocketPair implements Closeable {
        final ServerSocket serverSocket;
        final Socket clientSocket;
        final Socket serverSideSocket;

        SocketPair(ServerSocket ss, Socket client, Socket serverSide) {
            this.serverSocket = ss;
            this.clientSocket = client;
            this.serverSideSocket = serverSide;
        }

        @Override
        public void close() {
            try { clientSocket.close(); } catch (IOException ignored) {}
            try { serverSideSocket.close(); } catch (IOException ignored) {}
            try { serverSocket.close(); } catch (IOException ignored) {}
        }
    }

    private static SocketPair newSocketPair() throws Exception {
        ServerSocket ss = new ServerSocket(0);
        Socket client = new Socket("127.0.0.1", ss.getLocalPort());
        Socket serverSide = ss.accept();
        return new SocketPair(ss, client, serverSide);
    }

    private static BufferedReader clientReader(Socket clientSocket) throws IOException {
        return new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
    }

    private static String readLineWithTimeout(BufferedReader r, long timeoutMs) throws Exception {
        ExecutorService single = Executors.newSingleThreadExecutor();
        try {
            Future<String> f = single.submit(r::readLine);
            return f.get(timeoutMs, TimeUnit.MILLISECONDS);
        } finally {
            single.shutdownNow();
        }
    }

    private static String protocolError(ErrorCode code) {
        return new protocol.server.Error(code).transformToProtocolString();
    }

    private static String protocolWelcome(String name, Feature[] features) {
        return new protocol.server.Welcome(name, features).transformToProtocolString();
    }

    private static String protocolQueue() {
        return new protocol.server.Queue().transformToProtocolString();
    }


    private static Feature[] parseFeaturesViaReflection(ServerState state, String raw) {
        try {
            Method m = ServerState.class.getDeclaredMethod("parseFeatures", String.class);
            m.setAccessible(true);
            return (Feature[]) m.invoke(state, raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void assertEventually(long timeoutMs, Callable<Boolean> condition) throws Exception {
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < timeoutMs) {
            if (condition.call()) return;
            Thread.sleep(10);
        }
        fail("Condition not met within " + timeoutMs + "ms");
    }

    @Test
    void parseFeatures_blankOrNull_returnsEmpty() {
        ServerState state = new ServerState(null, 0);
        assertEquals(0, parseFeaturesViaReflection(state, null).length);
        assertEquals(0, parseFeaturesViaReflection(state, "").length);
        assertEquals(0, parseFeaturesViaReflection(state, "   ").length);
    }

    @Test
    void parseFeatures_collectsAndDeduplicates_knownLetters() {
        ServerState state = new ServerState(null, 0);

        Feature[] features = parseFeaturesViaReflection(state, "cClLmMxxx");

        assertTrue(Arrays.asList(features).contains(Feature.CHAT));
        assertTrue(Arrays.asList(features).contains(Feature.LOBBY));
        assertTrue(Arrays.asList(features).contains(Feature.MASTER));

        assertEquals(3, features.length);
    }


    @Test
    void handleHello_invalidName_sendsInvalidPlayerName_andRejects() throws Exception {
        ServerState state = new ServerState(null, 0);

        try (SocketPair pair = newSocketPair()) {
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);
            BufferedReader in = clientReader(pair.clientSocket);

            boolean ok = state.handleHello(handler, new String[]{"HELLO", "bad name with spaces"});
            assertFalse(ok);

            String line = readLineWithTimeout(in, 800);
            assertEquals(protocolError(ErrorCode.INVALID_PLAYER_NAME), line);
        }
    }

    @Test
    void handleHello_success_broadcastsWelcome_andAccepts() throws Exception {
        ServerState state = new ServerState(null, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);

            boolean okA = state.handleHello(ha, new String[]{"HELLO", "Alice", "CL"});
            assertTrue(okA);

            String welcomeA1 = readLineWithTimeout(ain, 800);
            assertEquals(protocolWelcome("Alice", parseFeaturesViaReflection(state, "CL")), welcomeA1);

            boolean okB = state.handleHello(hb, new String[]{"HELLO", "Bob", ""});
            assertTrue(okB);

            String welcomeA2 = readLineWithTimeout(ain, 800);
            String welcomeB1 = readLineWithTimeout(bin, 800);

            String expected = protocolWelcome("Bob", new Feature[0]);
            assertEquals(expected, welcomeA2);
            assertEquals(expected, welcomeB1);
        }
    }

    @Test
    void handleHello_nameInUse_sendsNameInUse_andRejects() throws Exception {

        ServerState state = new ServerState(3, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "SameName"}));

            readLineWithTimeout(ain, 800);

            boolean ok2 = state.handleHello(hb, new String[]{"HELLO", "SameName"});
            assertFalse(ok2);

            String err = readLineWithTimeout(bin, 800);
            assertEquals(protocolError(ErrorCode.NAME_IN_USE), err);
        }
    }

    @Test
    void handleHello_whenGameAlreadyStarted_sendsCommandNotAllowed() throws Exception {

        ServerState state = new ServerState(2, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair();
             SocketPair c = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);
            ClientHandler hc = new ClientHandler(c.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);
            BufferedReader cin = clientReader(c.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);
            readLineWithTimeout(bin, 800);


            assertEventually(1500, () -> state.getGameRoom() != null);

            boolean ok = state.handleHello(hc, new String[]{"HELLO", "Charlie"});
            assertFalse(ok);

            String err = readLineWithTimeout(cin, 800);
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), err);
        }
    }


    @Test
    void handleGameRequest_invalidNumberFormat_sendsCommandNotAllowed() throws Exception {
        ServerState state = new ServerState(null, 0);

        try (SocketPair a = newSocketPair()) {
            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            BufferedReader ain = clientReader(a.clientSocket);

            // Must be a known player to reach this method typically, but method itself checks parsing.
            state.handleGameRequest(ha, new String[]{"GAME", "nope"});

            String err = readLineWithTimeout(ain, 800);
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), err);
        }
    }

    @Test
    void handleGameRequest_outOfRange_sendsCommandNotAllowed() throws Exception {
        ServerState state = new ServerState(null, 2);

        try (SocketPair a = newSocketPair()) {
            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            BufferedReader ain = clientReader(a.clientSocket);

            state.handleGameRequest(ha, new String[]{"GAME", "1"});
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), readLineWithTimeout(ain, 800));

            state.handleGameRequest(ha, new String[]{"GAME", "7"});
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), readLineWithTimeout(ain, 800));

            state.handleGameRequest(ha, new String[]{"GAME", "1"});
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), readLineWithTimeout(ain, 800));
        }
    }

    @Test
    void handleGameRequest_acceptsWhenExpectedPlayersNull_sendsQueue_andStartsWhenEnoughPlayersJoin() throws Exception {
        ServerState state = new ServerState(null, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);

            state.handleGameRequest(ha, new String[]{"GAME", "2"});
            assertEquals(protocolQueue(), readLineWithTimeout(ain, 800));

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);
            readLineWithTimeout(bin, 800);

            assertEventually(1500, () -> state.getGameRoom() != null);
        }
    }

    @Test
    void handleGameRequest_mismatchWhenExpectedPlayersAlreadySet_sendsCommandNotAllowed() throws Exception {
        ServerState state = new ServerState(3, 0);

        try (SocketPair a = newSocketPair()) {
            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            BufferedReader ain = clientReader(a.clientSocket);

            state.handleGameRequest(ha, new String[]{"GAME", "2"});
            assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), readLineWithTimeout(ain, 800));
        }
    }

    @Test
    void handleGameRequest_whenRoomAlreadyExists_doesNotCreateNewRoom_andDoesNotSendQueue() throws Exception {
        ServerState state = new ServerState(2, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);

            assertEventually(1500, () -> state.getGameRoom() != null);
            Object existingRoom = state.getGameRoom();
            assertNotNull(existingRoom);

            for (int i = 0; i < 5; i++) {
                try {
                    String junk = readLineWithTimeout(ain, 120);
                    if (junk == null) break;
                } catch (TimeoutException ignored) {
                    break;
                }
            }


            state.handleGameRequest(ha, new String[]{"GAME", "2"});

            String queue = protocolQueue();
            boolean sawQueue = false;

            for (int i = 0; i < 8; i++) {
                try {
                    String line = readLineWithTimeout(ain, 150);
                    if (line == null) break;
                    if (line.equals(queue)) {
                        sawQueue = true;
                        break;
                    }
                } catch (TimeoutException ignored) {

                    break;
                }
            }

            assertFalse(sawQueue, "Should not send QUEUE when room already exists");

            assertSame(existingRoom, state.getGameRoom(), "Room must not be replaced by handleGameRequest");
        }
    }



    @Test
    void broadcast_sendsToAllJoinedClients() throws Exception {
        ServerState state = new ServerState(3, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);
            readLineWithTimeout(bin, 800);

            state.broadcast("PING");

            assertEquals("PING", readLineWithTimeout(ain, 800));
            assertEquals("PING", readLineWithTimeout(bin, 800));
        }
    }

    @Test
    void handleDisconnect_unknownHandler_noEffect() throws Exception {
        ServerState state = new ServerState(null, 0);

        try (SocketPair a = newSocketPair()) {
            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);

            assertDoesNotThrow(() -> state.handleDisconnect(ha));
        }
    }

    @Test
    void handleDisconnect_knownHandler_removesFromBroadcastList() throws Exception {

        ServerState state = new ServerState(3, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);
            BufferedReader bin = clientReader(b.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);
            readLineWithTimeout(bin, 800);


            state.handleDisconnect(hb);


            state.broadcast("AFTER");

            assertEquals("AFTER", readLineWithTimeout(ain, 800));
            assertThrows(TimeoutException.class, () -> readLineWithTimeout(bin, 150));
        }
    }

    @Test
    void handleDisconnect_whenRoomExists_callsRoomPlayerDisconnected_withoutCrashing() throws Exception {

        ServerState state = new ServerState(2, 0);

        try (SocketPair a = newSocketPair();
             SocketPair b = newSocketPair()) {

            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            ClientHandler hb = new ClientHandler(b.serverSideSocket, state);

            BufferedReader ain = clientReader(a.clientSocket);

            assertTrue(state.handleHello(ha, new String[]{"HELLO", "Alice"}));
            readLineWithTimeout(ain, 800);

            assertTrue(state.handleHello(hb, new String[]{"HELLO", "Bob"}));

            readLineWithTimeout(ain, 800);

            assertEventually(1500, () -> state.getGameRoom() != null);

            assertDoesNotThrow(() -> state.handleDisconnect(hb));
        }
    }

    @Test
    void endRoom_resetsGameRoomAndExpectedPlayers() throws Exception {
        ServerState state = new ServerState(2, 2);

        state.endRoom();
        assertNull(state.getGameRoom());

        try (SocketPair a = newSocketPair()) {
            ClientHandler ha = new ClientHandler(a.serverSideSocket, state);
            BufferedReader ain = clientReader(a.clientSocket);

            state.handleGameRequest(ha, new String[]{"GAME", "2"});
            assertEquals(protocolQueue(), readLineWithTimeout(ain, 800));
        }
    }

    @Test
    void constructor_expectedPlayersEqualsBotCount_startsBotsOnlyRoom() throws Exception {

        ServerState state = new ServerState(2, 2);

        assertEventually(1500, () -> state.getGameRoom() != null);
    }
}


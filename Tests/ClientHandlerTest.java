package Tests;

import networking.ClientHandler;
import networking.GameRoom;
import networking.ServerState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import protocol.Command;
import protocol.client.Game;
import protocol.client.Hello;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class ClientHandlerTest {

    private ExecutorService exec;

    @AfterEach
    void tearDown() {
        if (exec != null) exec.shutdownNow();
    }

    private static void invokePackagePrivateSetter(
            Object target,
            String methodName,
            Class<?> paramType,
            Object value
    ) {
        try {
            var m = target.getClass().getDeclaredMethod(methodName, paramType);
            m.setAccessible(true);
            m.invoke(target, value);
        } catch (Exception e) {
            throw new RuntimeException("Reflection failed for " + methodName, e);
        }
    }


    static class FakeGameRoom extends GameRoom {
        volatile int handleCommandCalls = 0;
        volatile ClientHandler lastHandler;
        volatile String lastCommand;
        volatile String[] lastParts;

        public FakeGameRoom(ServerState state, List<ClientHandler> validHandlers, int botCount) {
            super(state, validHandlers, botCount);
        }

        @Override
        public void handleCommand(ClientHandler handler, String command, String[] parts) {
            handleCommandCalls++;
            lastHandler = handler;
            lastCommand = command;
            lastParts = parts;
        }
    }


    static class FakeServerState extends ServerState {
        volatile int handleDisconnectCalls = 0;
        volatile int handleHelloCalls = 0;
        volatile int handleGameRequestCalls = 0;

        volatile ClientHandler lastHelloHandler;
        volatile String[] lastHelloParts;

        volatile ClientHandler lastGameHandler;
        volatile String[] lastGameParts;

        volatile FakeGameRoom room;
        volatile boolean helloAccepted = true;

        public FakeServerState() {
            super(2, 0);
        }

        public FakeServerState(Integer expectedPlayers, int botCount) {
            super(expectedPlayers, botCount);
        }

        @Override
        public void handleDisconnect(ClientHandler handler) {
            handleDisconnectCalls++;
        }

        @Override
        public boolean handleHello(ClientHandler handler, String[] parts) {
            handleHelloCalls++;
            lastHelloHandler = handler;
            lastHelloParts = parts;

            if (helloAccepted) {
                invokePackagePrivateSetter(handler, "setPlayerName", String.class, "Alice");
                invokePackagePrivateSetter(handler, "setFeatures", String.class, "F1");
                return true;
            }
            return false;
        }

        @Override
        public void handleGameRequest(ClientHandler handler, String[] parts) {
            handleGameRequestCalls++;
            lastGameHandler = handler;
            lastGameParts = parts;
        }

        @Override
        public GameRoom getGameRoom() {
            return room;
        }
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

    private static PrintWriter clientWriter(Socket clientSocket) throws IOException {
        return new PrintWriter(new BufferedWriter(
                new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8)
        ), true);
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


    @Test
    void send_nullMessage_doesNothing() throws Exception {
        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);

            BufferedReader in = clientReader(pair.clientSocket);

            handler.send(null);

            assertThrows(TimeoutException.class, () -> readLineWithTimeout(in, 150));

            handler.close();
        }
    }

    @Test
    void send_nonNull_sendsLineToClient() throws Exception {
        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);

            BufferedReader in = clientReader(pair.clientSocket);

            handler.send("PING");
            assertEquals("PING", readLineWithTimeout(in, 500));

            handler.close();
        }
    }

    @Test
    void run_ignoresBlankLines_trims_andProcessesHello() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);

            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);

            out.println("   ");
            out.println("\t");
            out.println("  " + Hello.COMMAND + "  ");

            pair.clientSocket.close();

            f.get(2, TimeUnit.SECONDS);

            assertEquals(1, state.handleHelloCalls);
            assertEquals("Alice", handler.getPlayerName());
            assertEquals("F1", handler.getFeatures());

            assertEquals(1, state.handleDisconnectCalls);
        }
    }

    @Test
    void run_beforeHello_nonHelloCommand_sendsError_andDisconnects() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);

            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);
            BufferedReader in = clientReader(pair.clientSocket);

            out.println("SOMETHING_ELSE");

            String err = readLineWithTimeout(in, 800);
            assertNotNull(err);
            String expected = new protocol.server.Error(protocol.common.ErrorCode.COMMAND_NOT_ALLOWED)
                    .transformToProtocolString();
            assertEquals(expected, err, "Expected protocol error line to match exactly");


            f.get(2, TimeUnit.SECONDS);

            assertEquals(0, state.handleHelloCalls, "HELLO must not be called here");
            assertEquals(1, state.handleDisconnectCalls);
        }
    }

    @Test
    void run_helloRejected_closesAndDisconnects() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            state.helloAccepted = false;

            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);
            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);
            out.println(Hello.COMMAND);

            f.get(2, TimeUnit.SECONDS);

            assertEquals(1, state.handleHelloCalls);
            assertNull(handler.getPlayerName(), "Player name should remain unset when HELLO is rejected");
            assertEquals(1, state.handleDisconnectCalls);
        }
    }

    @Test
    void run_afterHello_gameCommand_callsHandleGameRequest() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);
            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);

            out.println(Hello.COMMAND);

            out.println(Game.COMMAND + Command.SEPERATOR + "X");

            pair.clientSocket.close();
            f.get(2, TimeUnit.SECONDS);

            assertEquals(1, state.handleHelloCalls);
            assertEquals(1, state.handleGameRequestCalls);
            assertNotNull(state.lastGameParts);
            assertEquals(Game.COMMAND, state.lastGameParts[0].trim());
            assertEquals(1, state.handleDisconnectCalls);
        }
    }

    @Test
    void run_afterHello_nonGame_noRoom_sendsCommandNotAllowedError() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            state.room = null;

            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);
            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);
            BufferedReader in = clientReader(pair.clientSocket);

            out.println(Hello.COMMAND);
            out.println("MOVE" + Command.SEPERATOR + "1");

            String err = readLineWithTimeout(in, 800);
            assertNotNull(err);
            String expected = new protocol.server.Error(protocol.common.ErrorCode.COMMAND_NOT_ALLOWED)
                    .transformToProtocolString();
            assertEquals(expected, err, "Expected protocol error line to match exactly");


            pair.clientSocket.close();
            f.get(2, TimeUnit.SECONDS);

            assertEquals(1, state.handleDisconnectCalls);
        }
    }

    @Test
    void run_afterHello_nonGame_withRoom_delegatesToRoom_handleCommand() throws Exception {
        exec = Executors.newSingleThreadExecutor();

        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            SocketPair p1 = newSocketPair();
            SocketPair p2 = newSocketPair();

            FakeServerState roomState = new FakeServerState(); // can reuse
            ClientHandler h1 = new ClientHandler(p1.serverSideSocket, roomState);
            ClientHandler h2 = new ClientHandler(p2.serverSideSocket, roomState);


            FakeGameRoom room = new FakeGameRoom(state, List.of(h1, h2), 0);
            state.room = room;
            state.room = room;

            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);
            Future<?> f = exec.submit(handler);

            PrintWriter out = clientWriter(pair.clientSocket);

            out.println(Hello.COMMAND);

            out.println("mOvE" + Command.SEPERATOR + "A" + Command.SEPERATOR + "B");

            pair.clientSocket.close();
            f.get(2, TimeUnit.SECONDS);

            assertEquals(1, room.handleCommandCalls);
            assertSame(handler, room.lastHandler);
            assertEquals("MOVE", room.lastCommand, "Command should be normalized to upper case");
            assertNotNull(room.lastParts);
            assertEquals(3, room.lastParts.length);
            p1.close();
            p2.close();
        }
    }

    @Test
    void close_isIdempotent_andDoesNotThrow() throws Exception {
        try (SocketPair pair = newSocketPair()) {
            FakeServerState state = new FakeServerState();
            ClientHandler handler = new ClientHandler(pair.serverSideSocket, state);

            assertDoesNotThrow(handler::close);
            assertDoesNotThrow(handler::close);
        }
    }
}


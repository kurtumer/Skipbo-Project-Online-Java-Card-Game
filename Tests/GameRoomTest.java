package Tests;

import networking.ClientHandler;
import networking.GameRoom;
import networking.ServerState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import protocol.Command;
import protocol.common.ErrorCode;

import java.io.*;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class GameRoomTest {

    private ExecutorService exec;

    @AfterEach
    void tearDown() {
        if (exec != null) exec.shutdownNow();
    }


    private static Object invoke(Object target, String methodName, Class<?>[] paramTypes, Object[] args) {
        try {
            Method m = target.getClass().getDeclaredMethod(methodName, paramTypes);
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (Exception e) {
            throw new RuntimeException("Reflection invoke failed: " + methodName, e);
        }
    }

    private static Object invokeStatic(Class<?> clazz, String methodName, Class<?>[] paramTypes, Object[] args) {
        try {
            Method m = clazz.getDeclaredMethod(methodName, paramTypes);
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (Exception e) {
            throw new RuntimeException("Reflection static invoke failed: " + methodName, e);
        }
    }

    private static Object newPrivateInner(Class<?> outer, String innerSimpleName, Class<?>[] ctorTypes, Object[] ctorArgs) {
        try {
            Class<?> inner = Class.forName(outer.getName() + "$" + innerSimpleName);
            Constructor<?> c = inner.getDeclaredConstructor(ctorTypes);
            c.setAccessible(true);
            return c.newInstance(ctorArgs);
        } catch (Exception e) {
            throw new RuntimeException("Reflection new inner failed: " + innerSimpleName, e);
        }
    }

    private static void invokePackagePrivateSetter(Object target, String methodName, Class<?> paramType, Object value) {
        try {
            Method m = target.getClass().getDeclaredMethod(methodName, paramType);
            m.setAccessible(true);
            m.invoke(target, value);
        } catch (Exception e) {
            throw new RuntimeException("Reflection failed for " + methodName, e);
        }
    }


    static class FakeServerState extends ServerState {
        volatile int endRoomCalls = 0;

        public FakeServerState() {
            super(2, 0);
        }

        @Override
        public void endRoom() {
            endRoomCalls++;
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

    private static String protocolError(ErrorCode code) {
        return new protocol.server.Error(code).transformToProtocolString();
    }



    private static class RoomFixture implements Closeable {
        final FakeServerState state;
        final SocketPair p1;
        final SocketPair p2;
        final ClientHandler h1;
        final ClientHandler h2;
        final BufferedReader c1in;
        final BufferedReader c2in;
        final PrintWriter c1out;
        final PrintWriter c2out;
        final GameRoom room;

        RoomFixture() throws Exception {
            state = new FakeServerState();

            p1 = newSocketPair();
            p2 = newSocketPair();

            h1 = new ClientHandler(p1.serverSideSocket, state);
            h2 = new ClientHandler(p2.serverSideSocket, state);

            invokePackagePrivateSetter(h1, "setPlayerName", String.class, "Alice");
            invokePackagePrivateSetter(h2, "setPlayerName", String.class, "Bob");

            c1in = clientReader(p1.clientSocket);
            c2in = clientReader(p2.clientSocket);
            c1out = clientWriter(p1.clientSocket);
            c2out = clientWriter(p2.clientSocket);

            room = new GameRoom(state, List.of(h1, h2), 0);
        }

        @Override
        public void close() {
            try { p1.close(); } catch (Exception ignored) {}
            try { p2.close(); } catch (Exception ignored) {}
        }
    }


    @Test
    void start_broadcastsSomeLinesToAllPlayers() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {
            fx.room.start();

            String a1 = readLineWithTimeout(fx.c1in, 1000);
            String b1 = readLineWithTimeout(fx.c2in, 1000);

            assertNotNull(a1);
            assertNotNull(b1);

            assertFalse(a1.isBlank());
            assertFalse(b1.isBlank());
        }
    }

    @Test
    void handleCommand_unknownPlayerName_rejected() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {
            SocketPair p3 = newSocketPair();
            try {
                ClientHandler outsider = new ClientHandler(p3.serverSideSocket, fx.state);
                BufferedReader outsiderIn = clientReader(p3.clientSocket);

                fx.room.handleCommand(outsider, "HAND", new String[]{"HAND"});

                String err = readLineWithTimeout(outsiderIn, 800);
                assertEquals(protocolError(ErrorCode.COMMAND_NOT_ALLOWED), err);
            } finally {
                p3.close();
            }
        }
    }

    @Test
    void handleCommand_invalidCommand_sendsInvalidCommandError() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {
            fx.room.handleCommand(fx.h1, "WTF", new String[]{"WTF"});
            String line = readLineWithTimeout(fx.c1in, 800);
            assertEquals(protocolError(ErrorCode.INVALID_COMMAND), line);
        }
    }

    @Test
    void playerDisconnected_whenActivePlayersDropsBelow2_endsRoom() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {

            fx.room.playerDisconnected("Bob");
            assertEquals(1, fx.state.endRoomCalls);
        }
    }


    @Test
    void positionSpec_parse_cases() throws Exception {

        Class<?> roomClass = GameRoom.class;

        Object s = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"S"});
        assertNotNull(s);

        Object h = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"H.SB"});
        assertNotNull(h);

        Object d0 = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"D.0"});
        assertNotNull(d0);

        Object b3 = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"B.3"});
        assertNotNull(b3);

        Object bad1 = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"H."});   // empty value -> null
        assertNull(bad1);

        Object bad2 = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"D.99"}); // out of range -> null
        assertNull(bad2);

        Object bad3 = invokeStatic(Class.forName(roomClass.getName() + "$PositionSpec"),
                "parse", new Class<?>[]{String.class}, new Object[]{"X"});    // unknown format -> null
        assertNull(bad3);
    }

    @Test
    void cardSpec_parse_cases_and_matches() throws Exception {
        Class<?> cardSpecClass = Class.forName(GameRoom.class.getName() + "$CardSpec");

        Object sb = invokeStatic(cardSpecClass, "parse", new Class<?>[]{String.class}, new Object[]{"SB"});
        assertNotNull(sb);

        Object sb5 = invokeStatic(cardSpecClass, "parse", new Class<?>[]{String.class}, new Object[]{"SB5"});
        assertNotNull(sb5);

        Object n7 = invokeStatic(cardSpecClass, "parse", new Class<?>[]{String.class}, new Object[]{"7"});
        assertNotNull(n7);

        Object badNum = invokeStatic(cardSpecClass, "parse", new Class<?>[]{String.class}, new Object[]{"13"});
        assertNull(badNum);

        Object badSb = invokeStatic(cardSpecClass, "parse", new Class<?>[]{String.class}, new Object[]{"SB0"});
        assertNull(badSb);
    }

    @Test
    void cardToProtocol_null_isX_wild_isSB_number_isDigits() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {

            Method m = GameRoom.class.getDeclaredMethod("cardToProtocol", Local.Model.Card.class);
            m.setAccessible(true);

            assertEquals("X", (String) m.invoke(fx.room, new Object[]{null}));

            Local.Model.Card wild = new Local.Model.Card(0, Local.Model.Card.CardColor.WILD);
            assertEquals("SB", (String) m.invoke(fx.room, wild));

            Local.Model.Card seven = new Local.Model.Card(7, Local.Model.Card.CardColor.RED);
            assertEquals("7", (String) m.invoke(fx.room, seven));
        }
    }

    @Test
    void isMoveShapeValid_branches() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {

            Class<?> posSpecClass = Class.forName(GameRoom.class.getName() + "$PositionSpec");
            Method parse = posSpecClass.getDeclaredMethod("parse", String.class);
            parse.setAccessible(true);

            Object fromStock = parse.invoke(null, "S");
            Object toBuild = parse.invoke(null, "B.0");
            Object toDiscard = parse.invoke(null, "D.0");
            Object fromHand = parse.invoke(null, "H.7");
            Object fromDiscard = parse.invoke(null, "D.1");

            Method isValid = GameRoom.class.getDeclaredMethod("isMoveShapeValid", posSpecClass, posSpecClass);
            isValid.setAccessible(true);

            assertTrue((Boolean) isValid.invoke(fx.room, fromStock, toBuild));
            assertFalse((Boolean) isValid.invoke(fx.room, fromStock, toDiscard));

            assertTrue((Boolean) isValid.invoke(fx.room, fromHand, toBuild));
            assertTrue((Boolean) isValid.invoke(fx.room, fromHand, toDiscard));

            assertTrue((Boolean) isValid.invoke(fx.room, fromDiscard, toBuild));
            assertFalse((Boolean) isValid.invoke(fx.room, fromDiscard, toDiscard));
        }
    }

    @Test
    void toProtocolCard_returnsNullOnProtocolException() throws Exception {
        try (RoomFixture fx = new RoomFixture()) {

            Method m = GameRoom.class.getDeclaredMethod("toProtocolCard", Local.Model.Card.class);
            m.setAccessible(true);

            assertNull(m.invoke(fx.room, new Object[]{null}));


            Local.Model.Card wild = new Local.Model.Card(0, Local.Model.Card.CardColor.WILD);
            Object pWild = m.invoke(fx.room, wild);
            assertNotNull(pWild);


            Local.Model.Card invalid = new Local.Model.Card(0, Local.Model.Card.CardColor.RED);
            Object pInvalid = m.invoke(fx.room, invalid);
            assertNull(pInvalid);
        }
    }
}


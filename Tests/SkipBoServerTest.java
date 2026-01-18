package Tests;

import networking.SkipBoServer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class SkipBoServerTest {

    private static String runMainAndCaptureOut(String... args) throws Exception {
        PrintStream oldOut = System.out;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(baos, true, StandardCharsets.UTF_8);
        System.setOut(ps);
        try {
            SkipBoServer.main(args);
        } finally {
            System.setOut(oldOut);
        }
        return baos.toString(StandardCharsets.UTF_8);
    }

    @Test
    void main_noArgs_printsUsageAndReturns() throws Exception {
        String out = runMainAndCaptureOut();
        assertTrue(out.contains("Usage: java networking.SkipBoServer <port> [players] [bots]"));
    }

    @Test
    void main_nonNumericArgs_printsNumberErrorAndReturns() throws Exception {
        String out = runMainAndCaptureOut("abc");
        assertTrue(out.contains("Port, players, and bots must be numbers."));
    }

    @Test
    void main_playersOutOfRange_low_printsRangeErrorAndReturns() throws Exception {
        String out = runMainAndCaptureOut("12345", "1");
        assertTrue(out.contains("Players must be between 2 and 6."));
    }

    @Test
    void main_playersOutOfRange_high_printsRangeErrorAndReturns() throws Exception {
        String out = runMainAndCaptureOut("12345", "7");
        assertTrue(out.contains("Players must be between 2 and 6."));
    }

    @Test
    void main_botsWithoutPlayers_printsErrorAndReturns() throws Exception {

        String out = runMainAndCaptureOut("12345", /* players missing */ "", "1");

        assertTrue(out.contains("Port, players, and bots must be numbers."));
    }

    @Test
    void main_botsOutOfRange_negative_printsBotsRangeErrorAndReturns() throws Exception {
        String out = runMainAndCaptureOut("12345", "2", "-1");
        assertTrue(out.contains("Bots must be between 0 and players."));
    }

    @Test
    void main_botsOutOfRange_moreThanPlayers_printsBotsRangeErrorAndReturns() throws Exception {
        String out = runMainAndCaptureOut("12345", "2", "3");
        assertTrue(out.contains("Bots must be between 0 and players."));
    }

    @Test
    void main_numberFormat_inPlayersOrBots_printsNumberErrorAndReturns() throws Exception {
        String out1 = runMainAndCaptureOut("12345", "x");
        assertTrue(out1.contains("Port, players, and bots must be numbers."));

        String out2 = runMainAndCaptureOut("12345", "2", "x");
        assertTrue(out2.contains("Port, players, and bots must be numbers."));
    }

    @Test
    void main_bindException_printsServerErrorAndReturns() throws Exception {

        int port;
        try (ServerSocket blocker = new ServerSocket(0)) {
            port = blocker.getLocalPort();

            String out = runMainAndCaptureOut(String.valueOf(port), "2", "0");

            assertTrue(out.contains("Server error:"), "Expected a server error message, got:\n" + out);
        }
    }
}


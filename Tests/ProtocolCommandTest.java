package Tests;

import org.junit.jupiter.api.Test;
import protocol.ProtocolException;
import protocol.client.End;
import protocol.client.Game;
import protocol.client.Hand;
import protocol.client.Play;
import protocol.client.Table;
import protocol.common.Card;
import protocol.common.ErrorCode;
import protocol.common.Feature;
import protocol.common.position.DrawPilePosition;
import protocol.common.position.HandPosition;
import protocol.common.position.NumberedPilePosition;
import protocol.common.position.StockPilePosition;
import protocol.server.Queue;
import protocol.server.Start;
import protocol.server.Stock;
import protocol.server.Turn;
import protocol.server.Welcome;

import javax.swing.text.Position;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ProtocolCommandTest {

    private static final class DummyPosition implements Position {
        private final String value;

        private DummyPosition(String value) {
            this.value = value;
        }

        @Override
        public int getOffset() {
            return 0;
        }

        @Override
        public String toString() {
            return value;
        }
    }

    @Test
    void helloAndWelcomeSortFeatures() {
        Feature[] features = {Feature.MASTER, Feature.CHAT, Feature.LOBBY};
        assertEquals("HELLO~Alice~CLM", new protocol.client.Hello("Alice", features).transformToProtocolString());
        assertEquals("WELCOME~Alice~CLM", new Welcome("Alice", features).transformToProtocolString());
    }

    @Test
    void clientCommandsSerializeCorrectly() throws ProtocolException {
        assertEquals("GAME~3", new Game(3).transformToProtocolString());
        assertEquals("END", new End().transformToProtocolString());
        assertEquals("HAND", new Hand().transformToProtocolString());
        assertEquals("TABLE", new Table().transformToProtocolString());

        HandPosition from = new HandPosition(new Card(7));
        NumberedPilePosition to = new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 2);
        assertEquals("PLAY~H.7~B.2", new Play(from, to).transformToProtocolString());
    }

    @Test
    void serverCommandsSerializeCorrectly() {
        assertEquals("QUEUE", new Queue().transformToProtocolString());
        assertEquals("START~Alice,Bob", new Start(new String[]{"Alice", "Bob"}).transformToProtocolString());
        assertEquals("TURN~Alice", new Turn("Alice").transformToProtocolString());
        assertEquals("STOCK~Alice~X", new Stock("Alice", null).transformToProtocolString());
        assertEquals("ERROR~205", new protocol.server.Error(ErrorCode.COMMAND_NOT_ALLOWED).transformToProtocolString());
        assertEquals("HAND~1,2,3", new protocol.server.Hand(new String[]{"1", "2", "3"}).transformToProtocolString());

        protocol.server.Round.Score[] scores = {
                new protocol.server.Round.Score("Alice", 10),
                new protocol.server.Round.Score("Bob", 5)
        };
        assertEquals("ROUND~Alice.10,Bob.5", new protocol.server.Round(scores).transformToProtocolString());

        protocol.server.Winner.Score[] winnerScores = {
                new protocol.server.Winner.Score("Alice", 500),
                new protocol.server.Winner.Score("Bob", 320)
        };
        assertEquals("WINNER~Alice.500,Bob.320", new protocol.server.Winner(winnerScores).transformToProtocolString());

        protocol.server.Table.PlayerTable[] players = {
                new protocol.server.Table.PlayerTable("Alice.SB", null, "1", "2", null, "4")
        };
        protocol.server.Table table = new protocol.server.Table(players, "1", null, "SB3", "4");
        assertEquals("TABLE~1.X.SB3.4~Alice.SB.1.2.X.4", table.transformToProtocolString());

        protocol.server.Play play = new protocol.server.Play(
                new DummyPosition("H.7"),
                new DummyPosition("B.0"),
                "Alice"
        );
        assertEquals("PLAY~Alice~H.7~B.0", play.transformToProtocolString());
    }

    @Test
    void positionAndCardSerializeCorrectly() throws ProtocolException {
        assertEquals("H.2", new HandPosition(new Card(2)).toString());
        assertEquals("H.SB", new HandPosition(new Card((Integer) null)).toString());
        assertEquals("SB4", new Card(Integer.valueOf(4)).toString());
        assertEquals("S", new StockPilePosition().toString());
        assertEquals("D", new DrawPilePosition().toString());
        assertEquals("B.3", new NumberedPilePosition(NumberedPilePosition.Pile.BUILDING_PILE, 3).toString());
        assertEquals("D.1", new NumberedPilePosition(NumberedPilePosition.Pile.DISCARD_PILE, 1).toString());
    }

    @Test
    void cardRejectsInvalidNumbers() {
        assertThrows(ProtocolException.class, () -> new Card(0));
        assertThrows(ProtocolException.class, () -> new Card(13));
    }

    @Test
    void protocolExceptionRetainsMessage() {
        ProtocolException exception = new ProtocolException("Bad protocol");
        assertEquals("Bad protocol", exception.getMessage());
    }
}

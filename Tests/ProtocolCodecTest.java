package Tests;

import org.junit.jupiter.api.Test;
import protocol.ProtocolCodec;
import protocol.common.Feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ProtocolCodecTest {

    @Test
    void featuresAreStrictAndSorted() {
        Feature[] features = ProtocolCodec.parseFeaturesStrict("CLM");
        assertNotNull(features);
        assertEquals(3, features.length);
        assertNull(ProtocolCodec.parseFeaturesStrict("LC"));
        assertNull(ProtocolCodec.parseFeaturesStrict("CC"));
        assertNull(ProtocolCodec.parseFeaturesStrict("CMX"));
    }

    @Test
    void cardTokenParsingMatchesProtocol() {
        assertNotNull(ProtocolCodec.parseCardToken("SB", false));
        assertNull(ProtocolCodec.parseCardToken("SB4", false));
        assertNotNull(ProtocolCodec.parseCardToken("SB4", true));
        assertNotNull(ProtocolCodec.parseCardToken("12", false));
        assertNull(ProtocolCodec.parseCardToken("13", false));
        assertNull(ProtocolCodec.parseCardToken("X", false));
    }

    @Test
    void positionTokenParsingMatchesProtocol() {
        ProtocolCodec.PositionToken stock = ProtocolCodec.parsePositionToken("S");
        assertNotNull(stock);
        assertEquals(ProtocolCodec.PositionKind.STOCK, stock.kind);

        ProtocolCodec.PositionToken hand = ProtocolCodec.parsePositionToken("H.7");
        assertNotNull(hand);
        assertEquals(ProtocolCodec.PositionKind.HAND, hand.kind);
        assertEquals("7", hand.cardToken);

        assertNull(ProtocolCodec.parsePositionToken("H.SB4"));

        ProtocolCodec.PositionToken discard = ProtocolCodec.parsePositionToken("D.0");
        assertNotNull(discard);
        assertEquals(ProtocolCodec.PositionKind.DISCARD, discard.kind);
        assertEquals(0, discard.index);

        ProtocolCodec.PositionToken build = ProtocolCodec.parsePositionToken("B.3");
        assertNotNull(build);
        assertEquals(ProtocolCodec.PositionKind.BUILD, build.kind);
        assertEquals(3, build.index);

        assertNull(ProtocolCodec.parsePositionToken("B.4"));
    }

    @Test
    void playerNameValidationMatchesProtocol() {
        assertTrue(ProtocolCodec.isValidPlayerName("A_B-9"));
        assertEquals(0, ProtocolCodec.parseFeaturesStrict("").length);
        assertEquals(false, ProtocolCodec.isValidPlayerName("Bad Name"));
        assertEquals(false, ProtocolCodec.isValidPlayerName("!bad"));
    }
}

package Tests;

import Local.Model.Card;
import Local.Model.Players.SmartStrategy;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SmartStrategyDistanceTest {

    @Test
    void cyclicDistanceWrapsAtTwelve() throws Exception {
        Method method = SmartStrategy.class.getDeclaredMethod("cyclicDistance", Card.class, Card.class);
        method.setAccessible(true);

        Card topTwelve = new Card(12, Card.CardColor.RED);
        Card nextOne = new Card(1, Card.CardColor.BLUE);
        int distance = (int) method.invoke(null, topTwelve, nextOne);
        assertEquals(1, distance);

        Card topTen = new Card(10, Card.CardColor.GREEN);
        Card valueOne = new Card(1, Card.CardColor.YELLOW);
        int distanceTwo = (int) method.invoke(null, topTen, valueOne);
        assertEquals(3, distanceTwo);
    }
}

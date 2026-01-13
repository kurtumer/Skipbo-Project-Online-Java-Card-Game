package Client.Model;

import java.util.List;

public class Protocol {
    private Protocol() {}
    public static String hello(String name, List<String> features) {
        String feats = String.join("", features);
        return "HELLO~" + name + "~" + feats;
    }

}

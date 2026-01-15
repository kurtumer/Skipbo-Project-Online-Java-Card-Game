package protocol.server;

import protocol.Command;

/**
 * Server command that broadcasts a chat message.
 */
public class Chat implements Command {
    public static final String COMMAND = "CHAT";
    public final String player;
    public final String message;

    public Chat(String player, String message) {
        this.player = player;
        this.message = message;
    }

    @Override
    public String transformToProtocolString() {
        return COMMAND
                + SEPERATOR
                + player
                + SEPERATOR
                + (message == null ? "" : message);
    }
}

package protocol.client;

import protocol.Command;

/**
 * Client command for sending a chat message.
 */
public class Chat implements Command {
    public static final String COMMAND = "CHAT";
    public final String message;

    public Chat(String message) {
        this.message = message;
    }

    @Override
    public String transformToProtocolString() {
        return COMMAND + SEPERATOR + (message == null ? "" : message);
    }
}

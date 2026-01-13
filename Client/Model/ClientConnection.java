package Client.Model;

import java.io.*;
import java.net.Socket;
import java.util.function.Consumer;

public class ClientConnection implements Closeable {

    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private Thread readerThread;

    public ClientConnection(String host, int port) throws IOException {
        this.socket = new Socket(host, port);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
    }

    public void sendLine(String line) {
        out.println(line);
    }

    public void startReading(Consumer<String> onLine, Consumer<Exception> onError) {
        readerThread = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    onLine.accept(line);
                }
                onError.accept(new EOFException("Server closed the connection"));
            } catch (Exception e) {
                onError.accept(e);
            }
        }, "client-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    @Override
    public void close() throws IOException {
        try { socket.close(); } finally {
        }
    }
}

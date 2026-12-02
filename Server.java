import java.io.*;
import java.net.*;

public class Server {
    public static void main(String[] args) throws IOException {
        try (ServerSocket server = new ServerSocket(6379)) {
            System.out.println("Listening on port 6379...");
            while (true) {
                try (Socket client = server.accept();
                     InputStream in = client.getInputStream()) {
                    System.out.println("Client connected");
                    byte[] buf = new byte[1024];
                    int n = in.read(buf);
                    if (n > 0) {
                        String raw = new String(buf, 0, n)
                            .replace("\r", "\\r").replace("\n", "\\n");
                        System.out.println("Got: " + raw);
                    }
                }
            }
        }
    }
}
import java.io.*;
import java.net.*;
import java.util.*;

public class Server {
    public static void main(String[] args) throws IOException {
        try (ServerSocket server = new ServerSocket(6379)) {
            System.out.println("Listening on port 6379...");
            while (true) {
                try (Socket client = server.accept()) {
                    System.out.println("Client connected");
                    RespParser parser = new RespParser(client.getInputStream());
                    OutputStream out = client.getOutputStream();
                    List<String> cmd;
                    while ((cmd = parser.readCommand()) != null) {
                        System.out.println("Command: " + cmd);
                        out.write(CommandHandler.handle(cmd));
                        out.flush();
                    }
                    System.out.println("Client disconnected");
                } catch (IOException e) {
                    System.out.println("Client error: " + e.getMessage());
                }
            }
        }
    }
}

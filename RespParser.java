import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class RespParser {
    private final InputStream in;

    public RespParser(InputStream raw) {
        this.in = new BufferedInputStream(raw);
    }

    // Returns one command like [SET, name, rushi], or null if the client disconnected
    public List<String> readCommand() throws IOException {
        int type = in.read();
        if (type == -1) return null;
        if (type != '*') throw new IOException("Expected '*' but got: " + (char) type);

        int count = Integer.parseInt(readLine());
        List<String> args = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            args.add(readBulkString());
        }
        return args;
    }

    private String readBulkString() throws IOException {
        int type = in.read();
        if (type != '$') throw new IOException("Expected '$' but got: " + type);

        int length = Integer.parseInt(readLine());
        byte[] data = in.readNBytes(length);
        if (data.length != length) throw new EOFException("Connection closed early");

        in.read(); // skip \r
        in.read(); // skip \n
        return new String(data, StandardCharsets.UTF_8);
    }

    // Reads characters until \r\n and returns the text before it
    private String readLine() throws IOException {
        StringBuilder sb = new StringBuilder();
        while (true) {
            int c = in.read();
            if (c == -1) throw new EOFException("Connection closed");
            if (c == '\r') {
                in.read(); // skip \n
                return sb.toString();
            }
            sb.append((char) c);
        }
    }
}
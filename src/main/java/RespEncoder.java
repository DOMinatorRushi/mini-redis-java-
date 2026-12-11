import java.nio.charset.StandardCharsets;

public class RespEncoder {
    public static byte[] simpleString(String s) {
        return ("+" + s + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] error(String message) {
        return ("-" + message + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] bulkString(String s) {
        if (s == null) return "$-1\r\n".getBytes(StandardCharsets.UTF_8);
        int byteLength = s.getBytes(StandardCharsets.UTF_8).length;
        return ("$" + byteLength + "\r\n" + s + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] integer(long n) {
        return (":" + n + "\r\n").getBytes(StandardCharsets.UTF_8);
    }
}

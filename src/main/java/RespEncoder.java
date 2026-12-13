import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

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

    // An array of bulk strings: *N, then N bulk strings
    public static byte[] array(List<String> items) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(("*" + items.size() + "\r\n").getBytes(StandardCharsets.UTF_8));
        for (String item : items) {
            out.writeBytes(bulkString(item));
        }
        return out.toByteArray();
    }

    // The null array, shown as (nil) by redis-cli
    public static byte[] nullArray() {
        return "*-1\r\n".getBytes(StandardCharsets.UTF_8);
    }
}

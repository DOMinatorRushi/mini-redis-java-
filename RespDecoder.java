import java.nio.charset.StandardCharsets;
import java.util.*;

public class RespDecoder {
    public static class Result {
        public final List<String> command;
        public final int consumed;

        Result(List<String> command, int consumed) {
            this.command = command;
            this.consumed = consumed;
        }
    }

    // Tries to read ONE full command from data[0..len).
    // Returns null if the command is not complete yet.
    public static Result decode(byte[] data, int len) {
        if (len == 0) return null;
        if (data[0] != '*') throw new IllegalArgumentException("Expected '*'");

        int[] pos = {1};
        Integer count = readInt(data, len, pos);
        if (count == null) return null;

        List<String> args = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (pos[0] >= len) return null;
            if (data[pos[0]] != '$') throw new IllegalArgumentException("Expected '$'");
            pos[0]++;

            Integer length = readInt(data, len, pos);
            if (length == null) return null;
            if (pos[0] + length + 2 > len) return null;

            args.add(new String(data, pos[0], length, StandardCharsets.UTF_8));
            pos[0] += length + 2;
        }
        return new Result(args, pos[0]);
    }

    // Reads a number that ends with \r\n. Returns null if the line is not complete.
    private static Integer readInt(byte[] data, int len, int[] pos) {
        for (int i = pos[0]; i + 1 < len; i++) {
            if (data[i] == '\r' && data[i + 1] == '\n') {
                int n = Integer.parseInt(new String(data, pos[0], i - pos[0], StandardCharsets.UTF_8));
                pos[0] = i + 2;
                return n;
            }
        }
        return null;
    }
}

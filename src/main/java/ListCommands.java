import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class ListCommands {
    private static final String NOT_INT = "ERR value is not an integer or out of range";

    public static void register(Map<String, Function<List<String>, byte[]>> commands) {
        commands.put("LPUSH", cmd -> push(cmd, true, "lpush"));
        commands.put("RPUSH", cmd -> push(cmd, false, "rpush"));
        commands.put("LPOP", cmd -> pop(cmd, true, "lpop"));
        commands.put("RPOP", cmd -> pop(cmd, false, "rpop"));
        commands.put("LRANGE", ListCommands::lrange);
        commands.put("LLEN", ListCommands::llen);
        commands.put("LINDEX", ListCommands::lindex);
    }

    // always read the store at call time, because tests swap it
    private static Store store() {
        return CommandHandler.store;
    }

    // LPUSH key value [value ...]
    private static byte[] push(List<String> cmd, boolean left, String name) {
        if (cmd.size() < 3) return wrongArgs(name);
        int size = store().push(cmd.get(1), cmd.subList(2, cmd.size()), left);
        return RespEncoder.integer(size);
    }

    // LPOP key [count]
    private static byte[] pop(List<String> cmd, boolean left, String name) {
        if (cmd.size() != 2 && cmd.size() != 3) return wrongArgs(name);
        boolean hasCount = cmd.size() == 3;
        int count = 1;
        if (hasCount) {
            Long n = parseLong(cmd.get(2));
            if (n == null) return RespEncoder.error(NOT_INT);
            if (n < 0) return RespEncoder.error("ERR value is out of range, must be positive");
            count = (int) Math.min(n, Integer.MAX_VALUE);
        }

        List<String> popped = store().pop(cmd.get(1), left, count);
        if (popped == null) {
            return hasCount ? RespEncoder.nullArray() : RespEncoder.bulkString(null);
        }
        if (hasCount) return RespEncoder.array(popped);
        return RespEncoder.bulkString(popped.get(0));
    }

    // LRANGE key start stop
    private static byte[] lrange(List<String> cmd) {
        if (cmd.size() != 4) return wrongArgs("lrange");
        Long start = parseLong(cmd.get(2));
        Long stop = parseLong(cmd.get(3));
        if (start == null || stop == null) return RespEncoder.error(NOT_INT);
        return RespEncoder.array(store().range(cmd.get(1), start, stop));
    }

    private static byte[] llen(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("llen");
        return RespEncoder.integer(store().llen(cmd.get(1)));
    }

    // LINDEX key index
    private static byte[] lindex(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("lindex");
        Long index = parseLong(cmd.get(2));
        if (index == null) return RespEncoder.error(NOT_INT);
        return RespEncoder.bulkString(store().lindex(cmd.get(1), index));
    }

    private static Long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

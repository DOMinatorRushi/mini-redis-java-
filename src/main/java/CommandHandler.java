import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class CommandHandler {
    private static final Map<String, Function<List<String>, byte[]>> COMMANDS = new HashMap<>();

    static {
        COMMANDS.put("PING", CommandHandler::ping);
        COMMANDS.put("ECHO", CommandHandler::echo);
    }

    public static byte[] handle(List<String> cmd) {
        if (cmd.isEmpty()) {
            return RespEncoder.error("ERR empty command");
        }
        Function<List<String>, byte[]> handler = COMMANDS.get(cmd.get(0).toUpperCase());
        if (handler == null) {
            return RespEncoder.error("ERR unknown command '" + cmd.get(0) + "'");
        }
        return handler.apply(cmd);
    }

    private static byte[] ping(List<String> cmd) {
        if (cmd.size() == 1) return RespEncoder.simpleString("PONG");
        if (cmd.size() == 2) return RespEncoder.bulkString(cmd.get(1));
        return wrongArgs("ping");
    }

    private static byte[] echo(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("echo");
        return RespEncoder.bulkString(cmd.get(1));
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

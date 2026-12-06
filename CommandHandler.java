import java.util.List;

public class CommandHandler {
    public static byte[] handle(List<String> cmd) {
        if (cmd.isEmpty()) {
            return RespEncoder.error("ERR empty command");
        }

        String name = cmd.get(0).toUpperCase();

        switch (name) {
            case "PING":
                if (cmd.size() == 1) return RespEncoder.simpleString("PONG");
                return RespEncoder.bulkString(cmd.get(1));

            case "ECHO":
                if (cmd.size() != 2) {
                    return RespEncoder.error("ERR wrong number of arguments for 'echo' command");
                }
                return RespEncoder.bulkString(cmd.get(1));

            default:
                return RespEncoder.error("ERR unknown command '" + cmd.get(0) + "'");
        }
    }
}

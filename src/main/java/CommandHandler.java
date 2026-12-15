import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class CommandHandler {
    public static Store store = new Store();

    private static final String NOT_INT = "ERR value is not an integer or out of range";
    private static final Map<String, Function<List<String>, byte[]>> COMMANDS = new HashMap<>();

    static {
        COMMANDS.put("PING", CommandHandler::ping);
        COMMANDS.put("ECHO", CommandHandler::echo);
        // Day 7 and 8
        COMMANDS.put("SET", CommandHandler::set);
        COMMANDS.put("GET", CommandHandler::get);
        COMMANDS.put("DEL", CommandHandler::del);
        COMMANDS.put("EXISTS", CommandHandler::exists);
        COMMANDS.put("DBSIZE", CommandHandler::dbsize);
        // Day 9
        COMMANDS.put("EXPIRE", cmd -> expire(cmd, 1000, "expire"));
        COMMANDS.put("PEXPIRE", cmd -> expire(cmd, 1, "pexpire"));
        COMMANDS.put("TTL", cmd -> ttl(cmd, true, "ttl"));
        COMMANDS.put("PTTL", cmd -> ttl(cmd, false, "pttl"));
        COMMANDS.put("PERSIST", CommandHandler::persist);
        // Day 12
        COMMANDS.put("INCR", cmd -> incr(cmd, 1, "incr", false));
        COMMANDS.put("DECR", cmd -> incr(cmd, -1, "decr", false));
        COMMANDS.put("INCRBY", cmd -> incr(cmd, 1, "incrby", true));
        COMMANDS.put("DECRBY", cmd -> incr(cmd, -1, "decrby", true));
        COMMANDS.put("APPEND", CommandHandler::append);
        COMMANDS.put("STRLEN", CommandHandler::strlen);
        COMMANDS.put("TYPE", CommandHandler::type);
        // Day 13
        ListCommands.register(COMMANDS);
        // Days 14 to 18
        HashCommands.register(COMMANDS);
        SetCommands.register(COMMANDS);
        KeyCommands.register(COMMANDS);
    }

    public static byte[] handle(List<String> cmd) {
        if (cmd.isEmpty()) {
            return RespEncoder.error("ERR empty command");
        }
        Function<List<String>, byte[]> handler = COMMANDS.get(cmd.get(0).toUpperCase());
        if (handler == null) {
            return RespEncoder.error("ERR unknown command '" + cmd.get(0) + "'");
        }
        try {
            return handler.apply(cmd);
        } catch (WrongTypeException e) {
            return RespEncoder.error(e.getMessage());
        }
    }

    // ---------- Week 1 ----------

    private static byte[] ping(List<String> cmd) {
        if (cmd.size() == 1) return RespEncoder.simpleString("PONG");
        if (cmd.size() == 2) return RespEncoder.bulkString(cmd.get(1));
        return wrongArgs("ping");
    }

    private static byte[] echo(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("echo");
        return RespEncoder.bulkString(cmd.get(1));
    }

    // ---------- Day 7 and 8: SET, GET, DEL, EXISTS ----------

    // SET key value [NX|XX] [EX seconds|PX milliseconds]
    private static byte[] set(List<String> cmd) {
        if (cmd.size() < 3) return wrongArgs("set");
        String key = cmd.get(1);
        String value = cmd.get(2);
        boolean nx = false, xx = false, hasExpiry = false;
        long expiresAt = -1;

        for (int i = 3; i < cmd.size(); i++) {
            String opt = cmd.get(i).toUpperCase();
            switch (opt) {
                case "NX":
                    nx = true;
                    break;
                case "XX":
                    xx = true;
                    break;
                case "EX":
                case "PX":
                    if (hasExpiry || i + 1 >= cmd.size()) return syntaxError();
                    Long n = parseLong(cmd.get(++i));
                    if (n == null) return RespEncoder.error(NOT_INT);
                    if (n <= 0) return RespEncoder.error("ERR invalid expire time in 'set' command");
                    long ms = opt.equals("EX") ? n * 1000 : n;
                    expiresAt = store.now() + ms;
                    hasExpiry = true;
                    break;
                default:
                    return syntaxError();
            }
        }
        if (nx && xx) return syntaxError();

        boolean exists = store.exists(key);
        if ((nx && exists) || (xx && !exists)) {
            return RespEncoder.bulkString(null); // condition failed: (nil)
        }
        store.set(key, value, expiresAt); // a plain SET also clears any old expiry
        return RespEncoder.simpleString("OK");
    }

    private static byte[] get(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("get");
        return RespEncoder.bulkString(store.get(cmd.get(1)));
    }

    private static byte[] del(List<String> cmd) {
        if (cmd.size() < 2) return wrongArgs("del");
        long removed = 0;
        for (int i = 1; i < cmd.size(); i++) {
            if (store.delete(cmd.get(i))) removed++;
        }
        return RespEncoder.integer(removed);
    }

    private static byte[] exists(List<String> cmd) {
        if (cmd.size() < 2) return wrongArgs("exists");
        long count = 0;
        for (int i = 1; i < cmd.size(); i++) {
            if (store.exists(cmd.get(i))) count++;
        }
        return RespEncoder.integer(count);
    }

    private static byte[] dbsize(List<String> cmd) {
        if (cmd.size() != 1) return wrongArgs("dbsize");
        return RespEncoder.integer(store.size());
    }

    // ---------- Day 9: expiry commands ----------

    private static byte[] expire(List<String> cmd, long unitMs, String name) {
        if (cmd.size() != 3) return wrongArgs(name);
        Long n = parseLong(cmd.get(2));
        if (n == null) return RespEncoder.error(NOT_INT);
        String key = cmd.get(1);
        if (!store.exists(key)) return RespEncoder.integer(0);
        if (n <= 0) {
            store.delete(key); // zero or negative time deletes the key
            return RespEncoder.integer(1);
        }
        store.expireAt(key, store.now() + n * unitMs);
        return RespEncoder.integer(1);
    }

    private static byte[] ttl(List<String> cmd, boolean seconds, String name) {
        if (cmd.size() != 2) return wrongArgs(name);
        long ms = store.ttlMillis(cmd.get(1));
        if (ms < 0) return RespEncoder.integer(ms); // -2 missing, -1 no expiry
        return RespEncoder.integer(seconds ? (ms + 500) / 1000 : ms);
    }

    private static byte[] persist(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("persist");
        return RespEncoder.integer(store.persist(cmd.get(1)) ? 1 : 0);
    }

    // ---------- Day 12: counters, APPEND, STRLEN, TYPE ----------

    // INCR / DECR take 2 words; INCRBY / DECRBY take 3 (the amount is the last one)
    private static byte[] incr(List<String> cmd, int sign, String name, boolean hasAmount) {
        if (cmd.size() != (hasAmount ? 3 : 2)) return wrongArgs(name);
        long amount = 1;
        if (hasAmount) {
            Long n = parseLong(cmd.get(2));
            if (n == null) return RespEncoder.error(NOT_INT);
            amount = n;
        }
        try {
            long delta = sign > 0 ? amount : Math.negateExact(amount);
            return RespEncoder.integer(store.incrBy(cmd.get(1), delta));
        } catch (NumberFormatException e) {
            return RespEncoder.error(NOT_INT);
        } catch (ArithmeticException e) {
            return RespEncoder.error("ERR increment or decrement would overflow");
        }
    }

    private static byte[] append(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("append");
        return RespEncoder.integer(store.append(cmd.get(1), cmd.get(2)));
    }

    private static byte[] strlen(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("strlen");
        return RespEncoder.integer(store.strlen(cmd.get(1)));
    }

    private static byte[] type(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("type");
        return RespEncoder.simpleString(store.type(cmd.get(1)));
    }

    // ---------- helpers ----------

    private static Long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static byte[] syntaxError() {
        return RespEncoder.error("ERR syntax error");
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

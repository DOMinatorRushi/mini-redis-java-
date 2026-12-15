import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class HashCommands {
    private static final String NOT_INT = "ERR value is not an integer or out of range";

    public static void register(Map<String, Function<List<String>, byte[]>> commands) {
        commands.put("HSET", HashCommands::hset);
        commands.put("HMSET", HashCommands::hmset);
        commands.put("HGET", HashCommands::hget);
        commands.put("HMGET", HashCommands::hmget);
        commands.put("HDEL", HashCommands::hdel);
        commands.put("HEXISTS", HashCommands::hexists);
        commands.put("HLEN", HashCommands::hlen);
        commands.put("HGETALL", HashCommands::hgetall);
        commands.put("HKEYS", cmd -> keysOrValues(cmd, true, "hkeys"));
        commands.put("HVALS", cmd -> keysOrValues(cmd, false, "hvals"));
        commands.put("HINCRBY", HashCommands::hincrby);
    }

    // always read the store at call time, because tests swap it
    private static Store store() {
        return CommandHandler.store;
    }

    // HSET key field value [field value ...]  ->  number of NEW fields
    private static byte[] hset(List<String> cmd) {
        if (cmd.size() < 4 || cmd.size() % 2 != 0) return wrongArgs("hset");
        return RespEncoder.integer(setFields(cmd));
    }

    private static byte[] hmset(List<String> cmd) {
        if (cmd.size() < 4 || cmd.size() % 2 != 0) return wrongArgs("hmset");
        setFields(cmd);
        return RespEncoder.simpleString("OK");
    }

    private static int setFields(List<String> cmd) {
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), true);
        int added = 0;
        for (int i = 2; i < cmd.size(); i += 2) {
            if (hash.put(cmd.get(i), cmd.get(i + 1)) == null) added++;
        }
        return added;
    }

    private static byte[] hget(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("hget");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        return RespEncoder.bulkString(hash == null ? null : hash.get(cmd.get(2)));
    }

    // HMGET key field [field ...]  ->  one entry per field, null for missing ones
    private static byte[] hmget(List<String> cmd) {
        if (cmd.size() < 3) return wrongArgs("hmget");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        List<String> out = new ArrayList<>();
        for (int i = 2; i < cmd.size(); i++) {
            out.add(hash == null ? null : hash.get(cmd.get(i)));
        }
        return RespEncoder.array(out);
    }

    private static byte[] hdel(List<String> cmd) {
        if (cmd.size() < 3) return wrongArgs("hdel");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        if (hash == null) return RespEncoder.integer(0);
        long removed = 0;
        for (int i = 2; i < cmd.size(); i++) {
            if (hash.remove(cmd.get(i)) != null) removed++;
        }
        store().cleanup(cmd.get(1));
        return RespEncoder.integer(removed);
    }

    private static byte[] hexists(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("hexists");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        return RespEncoder.integer(hash != null && hash.containsKey(cmd.get(2)) ? 1 : 0);
    }

    private static byte[] hlen(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("hlen");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        return RespEncoder.integer(hash == null ? 0 : hash.size());
    }

    // field, value, field, value ...
    private static byte[] hgetall(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("hgetall");
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        List<String> out = new ArrayList<>();
        if (hash != null) {
            for (Map.Entry<String, String> e : hash.entrySet()) {
                out.add(e.getKey());
                out.add(e.getValue());
            }
        }
        return RespEncoder.array(out);
    }

    private static byte[] keysOrValues(List<String> cmd, boolean keys, String name) {
        if (cmd.size() != 2) return wrongArgs(name);
        LinkedHashMap<String, String> hash = store().hashOf(cmd.get(1), false);
        List<String> out = new ArrayList<>();
        if (hash != null) out.addAll(keys ? hash.keySet() : hash.values());
        return RespEncoder.array(out);
    }

    // HINCRBY key field increment
    private static byte[] hincrby(List<String> cmd) {
        if (cmd.size() != 4) return wrongArgs("hincrby");
        long increment;
        try {
            increment = Long.parseLong(cmd.get(3));
        } catch (NumberFormatException e) {
            return RespEncoder.error(NOT_INT);
        }

        String key = cmd.get(1);
        String field = cmd.get(2);
        LinkedHashMap<String, String> hash = store().hashOf(key, true);
        long current = 0;
        String old = hash.get(field);
        try {
            if (old != null) current = Store.parseStrict(old);
            long result = Math.addExact(current, increment);
            hash.put(field, Long.toString(result));
            return RespEncoder.integer(result);
        } catch (NumberFormatException e) {
            store().cleanup(key);
            return RespEncoder.error("ERR hash value is not an integer");
        } catch (ArithmeticException e) {
            store().cleanup(key);
            return RespEncoder.error("ERR increment or decrement would overflow");
        }
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

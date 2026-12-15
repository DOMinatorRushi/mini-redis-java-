import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class SetCommands {
    public static void register(Map<String, Function<List<String>, byte[]>> commands) {
        commands.put("SADD", SetCommands::sadd);
        commands.put("SREM", SetCommands::srem);
        commands.put("SISMEMBER", SetCommands::sismember);
        commands.put("SMEMBERS", SetCommands::smembers);
        commands.put("SCARD", SetCommands::scard);
        commands.put("SINTER", cmd -> algebra(cmd, "inter", "sinter"));
        commands.put("SUNION", cmd -> algebra(cmd, "union", "sunion"));
        commands.put("SDIFF", cmd -> algebra(cmd, "diff", "sdiff"));
    }

    private static Store store() {
        return CommandHandler.store;
    }

    // SADD key member [member ...]  ->  number of NEW members
    private static byte[] sadd(List<String> cmd) {
        if (cmd.size() < 3) return wrongArgs("sadd");
        LinkedHashSet<String> set = store().setOf(cmd.get(1), true);
        long added = 0;
        for (int i = 2; i < cmd.size(); i++) {
            if (set.add(cmd.get(i))) added++;
        }
        return RespEncoder.integer(added);
    }

    private static byte[] srem(List<String> cmd) {
        if (cmd.size() < 3) return wrongArgs("srem");
        LinkedHashSet<String> set = store().setOf(cmd.get(1), false);
        if (set == null) return RespEncoder.integer(0);
        long removed = 0;
        for (int i = 2; i < cmd.size(); i++) {
            if (set.remove(cmd.get(i))) removed++;
        }
        store().cleanup(cmd.get(1));
        return RespEncoder.integer(removed);
    }

    private static byte[] sismember(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("sismember");
        LinkedHashSet<String> set = store().setOf(cmd.get(1), false);
        return RespEncoder.integer(set != null && set.contains(cmd.get(2)) ? 1 : 0);
    }

    // our members come back in the order they were added (real Redis does not promise an order)
    private static byte[] smembers(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("smembers");
        LinkedHashSet<String> set = store().setOf(cmd.get(1), false);
        return RespEncoder.array(set == null ? new ArrayList<String>() : new ArrayList<String>(set));
    }

    private static byte[] scard(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("scard");
        LinkedHashSet<String> set = store().setOf(cmd.get(1), false);
        return RespEncoder.integer(set == null ? 0 : set.size());
    }

    // SINTER, SUNION and SDIFF over one or more keys. A missing key counts as an empty set.
    private static byte[] algebra(List<String> cmd, String op, String name) {
        if (cmd.size() < 2) return wrongArgs(name);

        // read every key first, so a wrong type anywhere is an error
        List<Set<String>> sets = new ArrayList<>();
        for (int i = 1; i < cmd.size(); i++) {
            LinkedHashSet<String> s = store().setOf(cmd.get(i), false);
            sets.add(s == null ? new LinkedHashSet<String>() : s);
        }

        // work on a copy, so the stored sets never change
        LinkedHashSet<String> result = new LinkedHashSet<>(sets.get(0));
        for (int i = 1; i < sets.size(); i++) {
            switch (op) {
                case "inter":
                    result.retainAll(sets.get(i));
                    break;
                case "union":
                    result.addAll(sets.get(i));
                    break;
                default:
                    result.removeAll(sets.get(i));
            }
        }
        return RespEncoder.array(new ArrayList<String>(result));
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

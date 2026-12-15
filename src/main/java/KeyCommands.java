import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class KeyCommands {
    public static void register(Map<String, Function<List<String>, byte[]>> commands) {
        commands.put("KEYS", KeyCommands::keys);
        commands.put("RENAME", KeyCommands::rename);
        commands.put("FLUSHALL", KeyCommands::flush);
        commands.put("FLUSHDB", KeyCommands::flush);
        commands.put("SAVE", KeyCommands::save);
    }

    private static Store store() {
        return CommandHandler.store;
    }

    // KEYS pattern, where * matches anything, ? one character, [abc] a set, [^a] not in a set
    private static byte[] keys(List<String> cmd) {
        if (cmd.size() != 2) return wrongArgs("keys");
        Pattern pattern;
        try {
            pattern = Pattern.compile(globToRegex(cmd.get(1)), Pattern.DOTALL);
        } catch (PatternSyntaxException e) {
            return RespEncoder.array(new ArrayList<String>());
        }
        List<String> out = new ArrayList<>();
        for (String key : store().keys()) {
            if (pattern.matcher(key).matches()) out.add(key);
        }
        return RespEncoder.array(out);
    }

    static String globToRegex(String glob) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            switch (c) {
                case '*':
                    sb.append(".*");
                    break;
                case '?':
                    sb.append('.');
                    break;
                case '\\':
                    if (i + 1 < glob.length()) {
                        sb.append(Pattern.quote(String.valueOf(glob.charAt(++i))));
                    }
                    break;
                case '[': {
                    int end = glob.indexOf(']', i + 1);
                    if (end == -1) {
                        sb.append("\\[");
                        break;
                    }
                    String body = glob.substring(i + 1, end);
                    sb.append('[');
                    int start = 0;
                    if (body.startsWith("^")) {
                        sb.append('^');
                        start = 1;
                    }
                    for (int j = start; j < body.length(); j++) {
                        char b = body.charAt(j);
                        if (b == '\\' || b == '[' || b == ']' || b == '&' || b == '^') sb.append('\\');
                        sb.append(b);
                    }
                    sb.append(']');
                    i = end;
                    break;
                }
                default:
                    sb.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return sb.toString();
    }

    private static byte[] rename(List<String> cmd) {
        if (cmd.size() != 3) return wrongArgs("rename");
        if (!store().rename(cmd.get(1), cmd.get(2))) {
            return RespEncoder.error("ERR no such key");
        }
        return RespEncoder.simpleString("OK");
    }

    private static byte[] flush(List<String> cmd) {
        if (cmd.size() > 2) return wrongArgs(cmd.get(0).toLowerCase());
        store().clear();
        return RespEncoder.simpleString("OK");
    }

    // Day 18: write everything to disk right now
    private static byte[] save(List<String> cmd) {
        if (cmd.size() != 1) return wrongArgs("save");
        try {
            Snapshot.save(store(), Snapshot.file);
            return RespEncoder.simpleString("OK");
        } catch (IOException e) {
            return RespEncoder.error("ERR could not save: " + e.getMessage());
        }
    }

    private static byte[] wrongArgs(String name) {
        return RespEncoder.error("ERR wrong number of arguments for '" + name + "' command");
    }
}

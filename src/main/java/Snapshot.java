import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

// File format: "MINIREDIS1", the number of keys, then for each key:
// the key, its expiry time (-1 = none), a type byte and the value.
// Every string is a 4-byte length followed by its UTF-8 bytes.
public class Snapshot {
    public static Path file = Path.of("dump.mrdb");
    public static boolean dirty = false; // true when there is something that is not saved yet

    private static final String MAGIC = "MINIREDIS1";
    private static final int STRING = 0, LIST = 1, HASH = 2, SET = 3;

    // Writes to a temporary file first, so a crash never leaves a half-written snapshot
    public static int save(Store store, Path path) throws IOException {
        List<Store.Item> items = store.items();
        Path tmp = Path.of(path.toString() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
            writeStr(out, MAGIC);
            out.writeInt(items.size());
            for (Store.Item item : items) {
                writeStr(out, item.key);
                out.writeLong(item.expiresAt);
                writeValue(out, item.value);
            }
        }
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        dirty = false;
        return items.size();
    }

    // Returns how many keys were loaded, or -1 if there is no file.
    // Keys that expired while the server was off are skipped.
    public static int load(Store store, Path path) throws IOException {
        if (!Files.exists(path)) return -1;
        int loaded = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            if (!MAGIC.equals(readStr(in))) throw new IOException("Not a mini-redis snapshot");
            int count = in.readInt();
            long now = store.now();
            for (int i = 0; i < count; i++) {
                String key = readStr(in);
                long expiresAt = in.readLong();
                Object value = readValue(in);
                if (expiresAt != -1 && expiresAt <= now) continue;
                store.setRaw(key, value, expiresAt);
                loaded++;
            }
        }
        dirty = false;
        return loaded;
    }

    private static void writeValue(DataOutputStream out, Object v) throws IOException {
        if (v instanceof String) {
            out.writeByte(STRING);
            writeStr(out, (String) v);
        } else if (v instanceof LinkedList) {
            Collection<?> items = (Collection<?>) v;
            out.writeByte(LIST);
            out.writeInt(items.size());
            for (Object o : items) writeStr(out, (String) o);
        } else if (v instanceof LinkedHashMap) {
            Map<?, ?> m = (Map<?, ?>) v;
            out.writeByte(HASH);
            out.writeInt(m.size());
            for (Map.Entry<?, ?> e : m.entrySet()) {
                writeStr(out, (String) e.getKey());
                writeStr(out, (String) e.getValue());
            }
        } else if (v instanceof LinkedHashSet) {
            Collection<?> items = (Collection<?>) v;
            out.writeByte(SET);
            out.writeInt(items.size());
            for (Object o : items) writeStr(out, (String) o);
        } else {
            throw new IOException("Cannot save a value of type " + v.getClass().getName());
        }
    }

    private static Object readValue(DataInputStream in) throws IOException {
        int type = in.readByte();
        switch (type) {
            case STRING:
                return readStr(in);
            case LIST: {
                LinkedList<String> list = new LinkedList<>();
                for (int n = in.readInt(); n > 0; n--) list.add(readStr(in));
                return list;
            }
            case HASH: {
                LinkedHashMap<String, String> hash = new LinkedHashMap<>();
                for (int n = in.readInt(); n > 0; n--) {
                    String field = readStr(in);
                    hash.put(field, readStr(in));
                }
                return hash;
            }
            case SET: {
                LinkedHashSet<String> set = new LinkedHashSet<>();
                for (int n = in.readInt(); n > 0; n--) set.add(readStr(in));
                return set;
            }
            default:
                throw new IOException("Unknown value type: " + type);
        }
    }

    private static void writeStr(DataOutputStream out, String s) throws IOException {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readStr(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > 512 * 1024 * 1024) throw new IOException("Bad string length: " + length);
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}

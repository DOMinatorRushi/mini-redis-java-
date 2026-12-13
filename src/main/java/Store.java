import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

public class Store {
    private static class Entry {
        Object value; // a String, or a LinkedList<String> for lists
        long expiresAt; // -1 means "never expires"

        Entry(Object value, long expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, Entry> map = new HashMap<>();
    private final LongSupplier clock;

    public Store() {
        this(System::currentTimeMillis);
    }

    // the clock is injectable so tests can move time forward
    public Store(LongSupplier clock) {
        this.clock = clock;
    }

    public long now() {
        return clock.getAsLong();
    }

    // Lazy expiry: an expired key is removed the moment someone looks at it
    private Entry live(String key) {
        Entry e = map.get(key);
        if (e == null) return null;
        if (e.expiresAt != -1 && e.expiresAt <= clock.getAsLong()) {
            map.remove(key);
            return null;
        }
        return e;
    }

    // returns null if missing, throws WrongTypeException if the key is not a string
    public String get(String key) {
        Entry e = live(key);
        if (e == null) return null;
        if (!(e.value instanceof String)) throw new WrongTypeException();
        return (String) e.value;
    }

    public void set(String key, String value, long expiresAt) {
        map.put(key, new Entry(value, expiresAt));
    }

    // stores any kind of value (used by tests)
    public void setRaw(String key, Object value, long expiresAt) {
        map.put(key, new Entry(value, expiresAt));
    }

    public String type(String key) {
        Entry e = live(key);
        if (e == null) return "none";
        if (e.value instanceof String) return "string";
        if (e.value instanceof LinkedList) return "list";
        return "unknown";
    }

    public boolean exists(String key) {
        return live(key) != null;
    }

    public boolean delete(String key) {
        return live(key) != null && map.remove(key) != null;
    }

    // ---------- Day 12: counters and string helpers ----------

    public long incrBy(String key, long delta) {
        Entry e = live(key);
        if (e == null) {
            set(key, Long.toString(delta), -1);
            return delta;
        }
        if (!(e.value instanceof String)) throw new WrongTypeException();
        long result = Math.addExact(parseStrict((String) e.value), delta);
        e.value = Long.toString(result); // the expiry stays untouched
        return result;
    }

    public int append(String key, String extra) {
        Entry e = live(key);
        if (e == null) {
            set(key, extra, -1);
            return byteLength(extra);
        }
        if (!(e.value instanceof String)) throw new WrongTypeException();
        String joined = (String) e.value + extra;
        e.value = joined;
        return byteLength(joined);
    }

    public int strlen(String key) {
        String v = get(key);
        return v == null ? 0 : byteLength(v);
    }

    private static int byteLength(String s) {
        return s.getBytes(StandardCharsets.UTF_8).length;
    }

    // Redis only accepts plain integers: no "+5", no "007", no "3.5"
    private static long parseStrict(String s) {
        if (!s.matches("0|-?[1-9][0-9]*")) throw new NumberFormatException();
        return Long.parseLong(s);
    }

    // ---------- Day 13: lists ----------

    // Finds the list at key. Missing key: returns null, or makes a new list if create is true.
    // Throws WrongTypeException if the key holds something else.
    @SuppressWarnings("unchecked")
    private LinkedList<String> listOf(String key, boolean create) {
        Entry e = live(key);
        if (e == null) {
            if (!create) return null;
            LinkedList<String> list = new LinkedList<>();
            map.put(key, new Entry(list, -1));
            return list;
        }
        if (!(e.value instanceof LinkedList)) throw new WrongTypeException();
        return (LinkedList<String>) e.value;
    }

    // LPUSH pushes each value onto the left in turn, RPUSH onto the right
    public int push(String key, List<String> values, boolean left) {
        LinkedList<String> list = listOf(key, true);
        for (String v : values) {
            if (left) list.addFirst(v);
            else list.addLast(v);
        }
        return list.size();
    }

    // Removes up to count items. Returns null if the key does not exist.
    // An emptied list is deleted, like in real Redis.
    public List<String> pop(String key, boolean left, int count) {
        LinkedList<String> list = listOf(key, false);
        if (list == null) return null;
        List<String> out = new ArrayList<>();
        while (out.size() < count && !list.isEmpty()) {
            out.add(left ? list.removeFirst() : list.removeLast());
        }
        if (list.isEmpty()) map.remove(key);
        return out;
    }

    // Items from start to stop, both included. Negative numbers count from the end.
    public List<String> range(String key, long start, long stop) {
        LinkedList<String> list = listOf(key, false);
        if (list == null) return List.of();
        int len = list.size();
        if (start < 0) start += len;
        if (start < 0) start = 0;
        if (stop < 0) stop += len;
        if (stop >= len) stop = len - 1;
        if (start > stop || start >= len) return List.of();
        return new ArrayList<>(list.subList((int) start, (int) stop + 1));
    }

    public int llen(String key) {
        LinkedList<String> list = listOf(key, false);
        return list == null ? 0 : list.size();
    }

    // null if the index is out of range
    public String lindex(String key, long index) {
        LinkedList<String> list = listOf(key, false);
        if (list == null) return null;
        if (index < 0) index += list.size();
        if (index < 0 || index >= list.size()) return null;
        return list.get((int) index);
    }

    // ---------- expiry ----------

    // milliseconds left; -2 = key missing, -1 = key has no expiry
    public long ttlMillis(String key) {
        Entry e = live(key);
        if (e == null) return -2;
        if (e.expiresAt == -1) return -1;
        return e.expiresAt - clock.getAsLong();
    }

    public boolean expireAt(String key, long expiresAt) {
        Entry e = live(key);
        if (e == null) return false;
        e.expiresAt = expiresAt;
        return true;
    }

    public boolean persist(String key) {
        Entry e = live(key);
        if (e == null || e.expiresAt == -1) return false;
        e.expiresAt = -1;
        return true;
    }

    public int size() {
        return map.size();
    }

    // Active expiry: remove every expired key, even if nobody asks for it
    public int sweep() {
        int before = map.size();
        long t = clock.getAsLong();
        map.values().removeIf(e -> e.expiresAt != -1 && e.expiresAt <= t);
        return before - map.size();
    }
}

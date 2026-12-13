import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

public class Store {
    private static class Entry {
        Object value; // a String today; lists, hashes and sets later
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

    // stores any kind of value (used by tests now, by lists and hashes later)
    public void setRaw(String key, Object value, long expiresAt) {
        map.put(key, new Entry(value, expiresAt));
    }

    public String type(String key) {
        Entry e = live(key);
        if (e == null) return "none";
        if (e.value instanceof String) return "string";
        return "unknown";
    }

    public boolean exists(String key) {
        return live(key) != null;
    }

    public boolean delete(String key) {
        return live(key) != null && map.remove(key) != null;
    }

    // ---------- Day 12: counters and string helpers ----------

    // Adds delta to the number stored at key (a missing key counts as 0).
    // Throws NumberFormatException if the value is not an integer,
    // ArithmeticException on overflow, WrongTypeException for non-strings.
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

    // Appends text and returns the new length in bytes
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

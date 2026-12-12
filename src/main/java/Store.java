import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

public class Store {
    private static class Entry {
        String value;
        long expiresAt; // -1 means "never expires"

        Entry(String value, long expiresAt) {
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

    public String get(String key) {
        Entry e = live(key);
        return e == null ? null : e.value;
    }

    public void set(String key, String value, long expiresAt) {
        map.put(key, new Entry(value, expiresAt));
    }

    public boolean exists(String key) {
        return live(key) != null;
    }

    public boolean delete(String key) {
        return live(key) != null && map.remove(key) != null;
    }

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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class StoreTest {
    long now;
    Store store;

    @BeforeEach
    void setUp() {
        now = 1000;
        store = new Store(() -> now);
    }

    @Test
    void setAndGet() {
        store.set("a", "1", -1);
        assertEquals("1", store.get("a"));
    }

    @Test
    void expiredKeyIsInvisible() {
        store.set("a", "1", now + 100);
        now += 100;
        assertNull(store.get("a"));
        assertEquals(0, store.size());
    }

    @Test
    void ttlOfMissingKeyIsMinusTwo() {
        assertEquals(-2, store.ttlMillis("nope"));
    }

    @Test
    void ttlOfKeyWithoutExpiryIsMinusOne() {
        store.set("a", "1", -1);
        assertEquals(-1, store.ttlMillis("a"));
    }

    @Test
    void sweepRemovesExpiredKeysWithoutAccess() {
        store.set("a", "1", now + 100);
        store.set("b", "2", -1);
        now += 200;
        assertEquals(1, store.sweep());
        assertEquals(1, store.size());
    }

    @Test
    void persistRemovesExpiry() {
        store.set("a", "1", now + 100);
        assertTrue(store.persist("a"));
        now += 500;
        assertEquals("1", store.get("a"));
    }
}

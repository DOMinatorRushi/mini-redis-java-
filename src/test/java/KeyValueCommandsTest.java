import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

public class KeyValueCommandsTest {
    long now;

    @BeforeEach
    void setUp() {
        now = 1000;
        CommandHandler.store = new Store(() -> now);
    }

    private String run(String... args) {
        return new String(CommandHandler.handle(List.of(args)), StandardCharsets.UTF_8);
    }

    @Test
    void setThenGet() {
        assertEquals("+OK\r\n", run("SET", "name", "rushi"));
        assertEquals("$5\r\nrushi\r\n", run("GET", "name"));
    }

    @Test
    void getMissingIsNull() {
        assertEquals("$-1\r\n", run("GET", "nope"));
    }

    @Test
    void setOverwrites() {
        run("SET", "k", "one");
        run("SET", "k", "two");
        assertEquals("$3\r\ntwo\r\n", run("GET", "k"));
    }

    @Test
    void valueWithSpacesIsKept() {
        run("SET", "a", "hello world");
        assertEquals("$11\r\nhello world\r\n", run("GET", "a"));
    }

    @Test
    void delCountsRemovedKeys() {
        run("SET", "a", "1");
        run("SET", "b", "2");
        assertEquals(":2\r\n", run("DEL", "a", "b", "c"));
        assertEquals(":0\r\n", run("DEL", "a"));
    }

    @Test
    void existsCountsExistingKeys() {
        run("SET", "a", "1");
        assertEquals(":2\r\n", run("EXISTS", "a", "a", "nope"));
    }

    @Test
    void setNxDoesNotOverwrite() {
        assertEquals("+OK\r\n", run("SET", "k", "v1", "NX"));
        assertEquals("$-1\r\n", run("SET", "k", "v2", "NX"));
        assertEquals("$2\r\nv1\r\n", run("GET", "k"));
    }

    @Test
    void setXxNeedsExistingKey() {
        assertEquals("$-1\r\n", run("SET", "k", "v", "XX"));
        run("SET", "k", "v");
        assertEquals("+OK\r\n", run("SET", "k", "v2", "XX"));
        assertEquals("$2\r\nv2\r\n", run("GET", "k"));
    }

    @Test
    void setWithExExpires() {
        run("SET", "k", "v", "EX", "10");
        now += 9999;
        assertEquals("$1\r\nv\r\n", run("GET", "k"));
        now += 1;
        assertEquals("$-1\r\n", run("GET", "k"));
    }

    @Test
    void setWithPxExpires() {
        run("SET", "k", "v", "PX", "500");
        now += 500;
        assertEquals("$-1\r\n", run("GET", "k"));
    }

    @Test
    void plainSetClearsTtl() {
        run("SET", "k", "v", "EX", "10");
        run("SET", "k", "v2");
        assertEquals(":-1\r\n", run("TTL", "k"));
    }

    @Test
    void ttlCodes() {
        assertEquals(":-2\r\n", run("TTL", "nope"));
        run("SET", "k", "v");
        assertEquals(":-1\r\n", run("TTL", "k"));
        run("SET", "k", "v", "EX", "10");
        assertEquals(":10\r\n", run("TTL", "k"));
        assertEquals(":10000\r\n", run("PTTL", "k"));
    }

    @Test
    void expireAndPersist() {
        run("SET", "k", "v");
        assertEquals(":1\r\n", run("EXPIRE", "k", "10"));
        assertEquals(":10\r\n", run("TTL", "k"));
        assertEquals(":1\r\n", run("PERSIST", "k"));
        assertEquals(":-1\r\n", run("TTL", "k"));
        assertEquals(":0\r\n", run("EXPIRE", "nope", "10"));
        assertEquals(":0\r\n", run("PERSIST", "k"));
    }

    @Test
    void expireWithZeroDeletesTheKey() {
        run("SET", "k", "v");
        assertEquals(":1\r\n", run("EXPIRE", "k", "0"));
        assertEquals("$-1\r\n", run("GET", "k"));
    }

    @Test
    void setSyntaxErrors() {
        assertEquals("-ERR syntax error\r\n", run("SET", "k", "v", "EX"));
        assertEquals("-ERR syntax error\r\n", run("SET", "k", "v", "FOO"));
        assertEquals("-ERR syntax error\r\n", run("SET", "k", "v", "NX", "XX"));
        assertEquals("-ERR syntax error\r\n", run("SET", "k", "v", "EX", "5", "PX", "5000"));
        assertEquals("-ERR value is not an integer or out of range\r\n", run("SET", "k", "v", "EX", "abc"));
        assertEquals("-ERR invalid expire time in 'set' command\r\n", run("SET", "k", "v", "EX", "0"));
    }

    @Test
    void getWithWrongArgumentCount() {
        assertTrue(run("GET").startsWith("-ERR wrong number of arguments for 'get'"));
        assertTrue(run("GET", "a", "b").startsWith("-ERR wrong number of arguments for 'get'"));
    }

    @Test
    void optionsAreCaseInsensitive() {
        assertEquals("+OK\r\n", run("set", "k", "v", "ex", "10", "nx"));
        assertEquals(":10\r\n", run("ttl", "k"));
    }
}

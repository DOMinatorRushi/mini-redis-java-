import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class HashCommandsTest extends CommandTestBase {
    private static final String NOT_INT = "-ERR value is not an integer or out of range\r\n";

    @Test
    void hsetCountsOnlyNewFields() {
        assertEquals(":2\r\n", run("HSET", "h", "a", "1", "b", "2"));
        assertEquals(":1\r\n", run("HSET", "h", "a", "9", "c", "3"));
        assertEquals("$1\r\n9\r\n", run("HGET", "h", "a"));
        assertEquals(":3\r\n", run("HLEN", "h"));
    }

    @Test
    void valuesKeepTheirSpaces() {
        run("HSET", "h", "a", "hello world");
        assertEquals("$11\r\nhello world\r\n", run("HGET", "h", "a"));
    }

    @Test
    void hmsetReturnsOk() {
        assertEquals("+OK\r\n", run("HMSET", "h", "a", "1", "b", "2"));
        assertEquals(":2\r\n", run("HLEN", "h"));
    }

    @Test
    void hgetOfMissingThingsIsNull() {
        assertEquals("$-1\r\n", run("HGET", "nope", "f"));
        run("HSET", "h", "a", "1");
        assertEquals("$-1\r\n", run("HGET", "h", "nope"));
    }

    @Test
    void hmgetKeepsTheOrderAndUsesNull() {
        run("HSET", "h", "a", "1", "b", "2");
        assertEquals(arr("1", null, "2"), run("HMGET", "h", "a", "x", "b"));
        assertEquals(arr((String) null), run("HMGET", "nope", "a"));
    }

    @Test
    void hdelCountsRemovedFields() {
        run("HSET", "h", "a", "1", "b", "2", "c", "3");
        assertEquals(":2\r\n", run("HDEL", "h", "a", "x", "c"));
        assertEquals(":1\r\n", run("HLEN", "h"));
        assertEquals(":0\r\n", run("HDEL", "nope", "a"));
    }

    @Test
    void emptyHashDisappears() {
        run("HSET", "h", "a", "1");
        run("HDEL", "h", "a");
        assertEquals(":0\r\n", run("EXISTS", "h"));
        assertEquals("+none\r\n", run("TYPE", "h"));
    }

    @Test
    void hexists() {
        run("HSET", "h", "a", "1");
        assertEquals(":1\r\n", run("HEXISTS", "h", "a"));
        assertEquals(":0\r\n", run("HEXISTS", "h", "b"));
        assertEquals(":0\r\n", run("HEXISTS", "nope", "a"));
    }

    @Test
    void hgetallIsAFlatArray() {
        run("HSET", "h", "a", "1", "b", "2");
        assertEquals(arr("a", "1", "b", "2"), run("HGETALL", "h"));
        assertEquals(arr(), run("HGETALL", "nope"));
    }

    @Test
    void hkeysAndHvals() {
        run("HSET", "h", "a", "1", "b", "2");
        assertEquals(arr("a", "b"), run("HKEYS", "h"));
        assertEquals(arr("1", "2"), run("HVALS", "h"));
        assertEquals(arr(), run("HKEYS", "nope"));
    }

    @Test
    void hincrby() {
        assertEquals(":5\r\n", run("HINCRBY", "h", "n", "5"));
        assertEquals(":3\r\n", run("HINCRBY", "h", "n", "-2"));
        assertEquals("$1\r\n3\r\n", run("HGET", "h", "n"));
    }

    @Test
    void hincrbyErrors() {
        run("HSET", "h", "s", "abc");
        assertEquals("-ERR hash value is not an integer\r\n", run("HINCRBY", "h", "s", "1"));
        run("HSET", "h", "big", "9223372036854775807");
        assertEquals("-ERR increment or decrement would overflow\r\n", run("HINCRBY", "h", "big", "1"));
        assertEquals(NOT_INT, run("HINCRBY", "nokey", "f", "abc"));
        assertEquals(":0\r\n", run("EXISTS", "nokey"));
    }

    @Test
    void wrongTypes() {
        run("SET", "s", "v");
        assertEquals(WRONGTYPE, run("HSET", "s", "a", "1"));
        assertEquals(WRONGTYPE, run("HGET", "s", "a"));
        assertEquals(WRONGTYPE, run("HLEN", "s"));
        run("RPUSH", "l", "a");
        assertEquals(WRONGTYPE, run("HGETALL", "l"));
        run("HSET", "h", "a", "1");
        assertEquals(WRONGTYPE, run("GET", "h"));
        assertEquals(WRONGTYPE, run("LPUSH", "h", "x"));
        assertEquals("+hash\r\n", run("TYPE", "h"));
    }

    @Test
    void wrongNumberOfArguments() {
        String hset = "-ERR wrong number of arguments for 'hset' command\r\n";
        assertEquals(hset, run("HSET", "h", "a"));
        assertEquals(hset, run("HSET", "h", "a", "1", "b"));
        assertEquals("-ERR wrong number of arguments for 'hget' command\r\n", run("HGET", "h", "a", "b"));
        assertEquals("-ERR wrong number of arguments for 'hdel' command\r\n", run("HDEL", "h"));
        assertEquals("-ERR wrong number of arguments for 'hgetall' command\r\n", run("HGETALL"));
    }

    @Test
    void hashesExpire() {
        run("HSET", "h", "a", "1");
        run("EXPIRE", "h", "10");
        now += 10000;
        assertEquals(":0\r\n", run("HLEN", "h"));
    }
}

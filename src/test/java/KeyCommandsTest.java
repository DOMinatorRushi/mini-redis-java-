import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class KeyCommandsTest extends CommandTestBase {
    @Test
    void keysMatchesGlobPatterns() {
        run("SET", "user:1", "a");
        run("SET", "user:2", "b");
        run("SET", "other", "x");
        assertEquals(arr("other", "user:1", "user:2"), run("KEYS", "*"));
        assertEquals(arr("user:1", "user:2"), run("KEYS", "user:*"));
        assertEquals(arr("user:1", "user:2"), run("KEYS", "user:?"));
        assertEquals(arr("user:1"), run("KEYS", "user:[1]"));
        assertEquals(arr("user:2"), run("KEYS", "user:[^1]"));
        assertEquals(arr("user:1", "user:2"), run("KEYS", "user:[1-2]"));
        assertEquals(arr("other", "user:1", "user:2"), run("KEYS", "[ou]*"));
        assertEquals(arr(), run("KEYS", "nomatch*"));
    }

    @Test
    void dotAndStarCanBeLiterals() {
        run("SET", "a.b", "1");
        run("SET", "aXb", "2");
        run("SET", "a*b", "3");
        assertEquals(arr("a.b"), run("KEYS", "a.b"));
        assertEquals(arr("a*b"), run("KEYS", "a\\*b"));
    }

    @Test
    void aBrokenPatternReturnsNothing() {
        run("SET", "k", "v");
        assertEquals(arr(), run("KEYS", "[]"));
    }

    @Test
    void keysSkipsExpiredKeys() {
        run("SET", "k", "v", "EX", "1");
        now += 1000;
        assertEquals(arr(), run("KEYS", "*"));
    }

    @Test
    void keysSeesEveryType() {
        run("RPUSH", "l", "a");
        run("HSET", "h", "f", "v");
        run("SADD", "s", "m");
        run("SET", "str", "v");
        assertEquals(arr("h", "l", "s", "str"), run("KEYS", "*"));
    }

    @Test
    void renameMovesTheValue() {
        run("SET", "a", "1");
        assertEquals("+OK\r\n", run("RENAME", "a", "b"));
        assertEquals("$-1\r\n", run("GET", "a"));
        assertEquals("$1\r\n1\r\n", run("GET", "b"));
    }

    @Test
    void renameErrorsAndEdgeCases() {
        assertEquals("-ERR no such key\r\n", run("RENAME", "nope", "x"));
        run("SET", "a", "1");
        assertEquals("+OK\r\n", run("RENAME", "a", "a"));
        assertEquals("$1\r\n1\r\n", run("GET", "a"));
    }

    @Test
    void renameOverwritesTheTarget() {
        run("SET", "a", "1");
        run("SET", "c", "2");
        run("RENAME", "a", "c");
        assertEquals("$1\r\n1\r\n", run("GET", "c"));
        assertEquals(":1\r\n", run("DBSIZE"));
    }

    @Test
    void renameMovesTheExpiryToo() {
        run("SET", "a", "1", "EX", "10");
        run("RENAME", "a", "b");
        assertEquals(":10\r\n", run("TTL", "b"));
        run("SET", "x", "1", "EX", "100");
        run("SET", "y", "2");
        run("RENAME", "y", "x");
        assertEquals(":-1\r\n", run("TTL", "x"));
    }

    @Test
    void renameWorksForEveryType() {
        run("RPUSH", "l", "a", "b");
        run("RENAME", "l", "l2");
        assertEquals(arr("a", "b"), run("LRANGE", "l2", "0", "-1"));
        assertEquals("+list\r\n", run("TYPE", "l2"));
    }

    @Test
    void flushallRemovesEverything() {
        run("SET", "a", "1");
        run("RPUSH", "l", "x");
        assertEquals("+OK\r\n", run("FLUSHALL"));
        assertEquals(":0\r\n", run("DBSIZE"));
        assertEquals("+OK\r\n", run("FLUSHDB"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals("-ERR wrong number of arguments for 'keys' command\r\n", run("KEYS"));
        assertEquals("-ERR wrong number of arguments for 'rename' command\r\n", run("RENAME", "a"));
    }
}

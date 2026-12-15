import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class SetCommandsTest extends CommandTestBase {
    @Test
    void saddIgnoresDuplicates() {
        assertEquals(":2\r\n", run("SADD", "s", "a", "b", "a"));
        assertEquals(":1\r\n", run("SADD", "s", "b", "c"));
        assertEquals(":3\r\n", run("SCARD", "s"));
    }

    @Test
    void smembersKeepsTheOrderOfInsertion() {
        run("SADD", "s", "a", "b", "c");
        assertEquals(arr("a", "b", "c"), run("SMEMBERS", "s"));
        assertEquals(arr(), run("SMEMBERS", "nope"));
    }

    @Test
    void sismember() {
        run("SADD", "s", "a");
        assertEquals(":1\r\n", run("SISMEMBER", "s", "a"));
        assertEquals(":0\r\n", run("SISMEMBER", "s", "b"));
        assertEquals(":0\r\n", run("SISMEMBER", "nope", "a"));
    }

    @Test
    void sremCountsRemovedMembers() {
        run("SADD", "s", "a", "b", "c");
        assertEquals(":1\r\n", run("SREM", "s", "a", "x"));
        assertEquals(":2\r\n", run("SCARD", "s"));
        assertEquals(":0\r\n", run("SREM", "nope", "a"));
    }

    @Test
    void emptySetDisappears() {
        run("SADD", "s", "a");
        run("SREM", "s", "a");
        assertEquals(":0\r\n", run("EXISTS", "s"));
        assertEquals("+none\r\n", run("TYPE", "s"));
        assertEquals(":0\r\n", run("SCARD", "s"));
    }

    @Test
    void typeIsSet() {
        run("SADD", "s", "a");
        assertEquals("+set\r\n", run("TYPE", "s"));
    }

    @Test
    void wrongTypes() {
        run("SET", "str", "v");
        assertEquals(WRONGTYPE, run("SADD", "str", "a"));
        assertEquals(WRONGTYPE, run("SCARD", "str"));
        run("RPUSH", "l", "a");
        assertEquals(WRONGTYPE, run("SMEMBERS", "l"));
        run("SADD", "s", "a");
        assertEquals(WRONGTYPE, run("GET", "s"));
        assertEquals(WRONGTYPE, run("LPUSH", "s", "x"));
        assertEquals(WRONGTYPE, run("HSET", "s", "f", "v"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals("-ERR wrong number of arguments for 'sadd' command\r\n", run("SADD", "s"));
        assertEquals("-ERR wrong number of arguments for 'sismember' command\r\n", run("SISMEMBER", "s"));
        assertEquals("-ERR wrong number of arguments for 'scard' command\r\n", run("SCARD"));
    }
}

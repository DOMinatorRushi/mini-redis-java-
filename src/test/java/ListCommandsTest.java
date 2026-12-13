import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class ListCommandsTest {
    long now;

    @BeforeEach
    void setUp() {
        now = 1000;
        CommandHandler.store = new Store(() -> now);
    }

    private String run(String... args) {
        return new String(CommandHandler.handle(List.of(args)), StandardCharsets.UTF_8);
    }

    // builds the expected RESP text for an array of strings
    private String arr(String... items) {
        StringBuilder sb = new StringBuilder("*" + items.length + "\r\n");
        for (String s : items) {
            sb.append("$").append(s.length()).append("\r\n").append(s).append("\r\n");
        }
        return sb.toString();
    }

    private static final String WRONGTYPE =
        "-WRONGTYPE Operation against a key holding the wrong kind of value\r\n";

    @Test
    void encoderArrays() {
        assertEquals("*2\r\n$1\r\na\r\n$2\r\nbc\r\n",
            new String(RespEncoder.array(List.of("a", "bc")), StandardCharsets.UTF_8));
        assertEquals("*0\r\n", new String(RespEncoder.array(List.of()), StandardCharsets.UTF_8));
        assertEquals("*-1\r\n", new String(RespEncoder.nullArray(), StandardCharsets.UTF_8));
    }

    @Test
    void rpushAppendsInOrder() {
        assertEquals(":3\r\n", run("RPUSH", "l", "a", "b", "c"));
        assertEquals(arr("a", "b", "c"), run("LRANGE", "l", "0", "-1"));
    }

    @Test
    void lpushReversesTheOrder() {
        assertEquals(":3\r\n", run("LPUSH", "l", "a", "b", "c"));
        assertEquals(arr("c", "b", "a"), run("LRANGE", "l", "0", "-1"));
    }

    @Test
    void lpushAndRpushMix() {
        run("RPUSH", "l", "b", "c");
        run("LPUSH", "l", "a");
        assertEquals(arr("a", "b", "c"), run("LRANGE", "l", "0", "-1"));
    }

    @Test
    void lrangeWithNegativeAndOutOfRangeIndexes() {
        run("RPUSH", "l", "a", "b", "c", "d");
        assertEquals(arr("b", "c"), run("LRANGE", "l", "1", "2"));
        assertEquals(arr("c", "d"), run("LRANGE", "l", "-2", "-1"));
        assertEquals(arr("a", "b", "c", "d"), run("LRANGE", "l", "-100", "100"));
        assertEquals(arr(), run("LRANGE", "l", "5", "10"));
        assertEquals(arr(), run("LRANGE", "l", "3", "1"));
        assertEquals(arr(), run("LRANGE", "nope", "0", "-1"));
    }

    @Test
    void popsReturnOneItem() {
        run("RPUSH", "l", "a", "b", "c");
        assertEquals("$1\r\na\r\n", run("LPOP", "l"));
        assertEquals("$1\r\nc\r\n", run("RPOP", "l"));
        assertEquals(":1\r\n", run("LLEN", "l"));
    }

    @Test
    void popWithCount() {
        run("RPUSH", "l", "a", "b", "c");
        assertEquals(arr("a", "b"), run("LPOP", "l", "2"));
        assertEquals(arr("c"), run("RPOP", "l", "10"));
    }

    @Test
    void popOnMissingKey() {
        assertEquals("$-1\r\n", run("LPOP", "nope"));
        assertEquals("*-1\r\n", run("LPOP", "nope", "2"));
    }

    @Test
    void emptyListDisappears() {
        run("RPUSH", "l", "a");
        run("LPOP", "l");
        assertEquals(":0\r\n", run("EXISTS", "l"));
        assertEquals("+none\r\n", run("TYPE", "l"));
        assertEquals(":0\r\n", run("LLEN", "l"));
    }

    @Test
    void popRejectsBadCounts() {
        run("RPUSH", "l", "a");
        assertEquals("-ERR value is out of range, must be positive\r\n", run("LPOP", "l", "-1"));
        assertEquals("-ERR value is not an integer or out of range\r\n", run("LPOP", "l", "x"));
    }

    @Test
    void lindexSupportsNegativeIndexes() {
        run("RPUSH", "l", "a", "b", "c");
        assertEquals("$1\r\na\r\n", run("LINDEX", "l", "0"));
        assertEquals("$1\r\nc\r\n", run("LINDEX", "l", "-1"));
        assertEquals("$-1\r\n", run("LINDEX", "l", "3"));
        assertEquals("$-1\r\n", run("LINDEX", "l", "-4"));
        assertEquals("$-1\r\n", run("LINDEX", "nope", "0"));
    }

    @Test
    void typeIsList() {
        run("RPUSH", "l", "a");
        assertEquals("+list\r\n", run("TYPE", "l"));
    }

    @Test
    void wrongTypeIsReportedBothWays() {
        run("SET", "s", "v");
        assertEquals(WRONGTYPE, run("LPUSH", "s", "x"));
        assertEquals(WRONGTYPE, run("LRANGE", "s", "0", "-1"));
        assertEquals(WRONGTYPE, run("LLEN", "s"));
        run("RPUSH", "l", "a");
        assertEquals(WRONGTYPE, run("GET", "l"));
        assertEquals(WRONGTYPE, run("INCR", "l"));
    }

    @Test
    void setOverwritesAList() {
        run("RPUSH", "k", "a");
        run("SET", "k", "v");
        assertEquals("+string\r\n", run("TYPE", "k"));
    }

    @Test
    void listsExpireLikeAnyKey() {
        run("RPUSH", "l", "a", "b");
        run("EXPIRE", "l", "10");
        now += 10000;
        assertEquals(":0\r\n", run("LLEN", "l"));
        assertEquals(":0\r\n", run("EXISTS", "l"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals("-ERR wrong number of arguments for 'lpush' command\r\n", run("LPUSH", "l"));
        assertEquals("-ERR wrong number of arguments for 'lrange' command\r\n", run("LRANGE", "l", "0"));
        assertEquals("-ERR wrong number of arguments for 'llen' command\r\n", run("LLEN"));
        assertEquals("-ERR wrong number of arguments for 'lpop' command\r\n", run("LPOP", "l", "1", "2"));
    }
}

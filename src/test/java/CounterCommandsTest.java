import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class CounterCommandsTest {
    long now;

    @BeforeEach
    void setUp() {
        now = 1000;
        CommandHandler.store = new Store(() -> now);
    }

    private String run(String... args) {
        return new String(CommandHandler.handle(List.of(args)), StandardCharsets.UTF_8);
    }

    private static final String NOT_INT = "-ERR value is not an integer or out of range\r\n";
    private static final String OVERFLOW = "-ERR increment or decrement would overflow\r\n";

    @Test
    void incrCreatesTheKeyAtOne() {
        assertEquals(":1\r\n", run("INCR", "c"));
        assertEquals(":2\r\n", run("INCR", "c"));
        assertEquals("$1\r\n2\r\n", run("GET", "c"));
    }

    @Test
    void decrGoesNegative() {
        assertEquals(":-1\r\n", run("DECR", "c"));
        assertEquals(":-2\r\n", run("DECR", "c"));
    }

    @Test
    void incrbyAndDecrby() {
        assertEquals(":10\r\n", run("INCRBY", "c", "10"));
        assertEquals(":7\r\n", run("DECRBY", "c", "3"));
        assertEquals(":9\r\n", run("INCRBY", "c", "2"));
    }

    @Test
    void valuesThatAreNotIntegersAreRejected() {
        run("SET", "k", "abc");
        assertEquals(NOT_INT, run("INCR", "k"));
        run("SET", "k", "3.5");
        assertEquals(NOT_INT, run("INCR", "k"));
        run("SET", "k", "+5");
        assertEquals(NOT_INT, run("INCR", "k"));
        run("SET", "k", "007");
        assertEquals(NOT_INT, run("INCR", "k"));
        run("SET", "k", "");
        assertEquals(NOT_INT, run("INCR", "k"));
    }

    @Test
    void counterKeepsItsExpiry() {
        run("SET", "k", "5", "EX", "10");
        assertEquals(":6\r\n", run("INCR", "k"));
        assertEquals(":10\r\n", run("TTL", "k"));
    }

    @Test
    void overflowIsAnError() {
        run("SET", "k", "9223372036854775807");
        assertEquals(OVERFLOW, run("INCR", "k"));
        assertEquals("$19\r\n9223372036854775807\r\n", run("GET", "k"));
        assertEquals(OVERFLOW, run("DECRBY", "k", "-9223372036854775808"));
    }

    @Test
    void badAmountIsRejected() {
        assertEquals(NOT_INT, run("INCRBY", "k", "abc"));
        assertEquals(NOT_INT, run("DECRBY", "k", "1.5"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals("-ERR wrong number of arguments for 'incr' command\r\n", run("INCR"));
        assertEquals("-ERR wrong number of arguments for 'incrby' command\r\n", run("INCRBY", "k"));
        assertEquals("-ERR wrong number of arguments for 'decr' command\r\n", run("DECR", "a", "b"));
    }

    @Test
    void appendAndStrlen() {
        assertEquals(":5\r\n", run("APPEND", "k", "hello"));
        assertEquals(":11\r\n", run("APPEND", "k", " world"));
        assertEquals("$11\r\nhello world\r\n", run("GET", "k"));
        assertEquals(":11\r\n", run("STRLEN", "k"));
        assertEquals(":0\r\n", run("STRLEN", "nope"));
    }

    @Test
    void strlenCountsBytesNotCharacters() {
        run("SET", "k", "\u20ac"); // the euro sign is 3 bytes in UTF-8
        assertEquals(":3\r\n", run("STRLEN", "k"));
    }

    @Test
    void typeCommand() {
        assertEquals("+none\r\n", run("TYPE", "nope"));
        run("SET", "k", "v");
        assertEquals("+string\r\n", run("TYPE", "k"));
    }

    @Test
    void wrongTypeIsReported() {
        CommandHandler.store.setRaw("l", new Object(), -1);
        String err = "-WRONGTYPE Operation against a key holding the wrong kind of value\r\n";
        assertEquals(err, run("GET", "l"));
        assertEquals(err, run("INCR", "l"));
        assertEquals(err, run("APPEND", "l", "x"));
    }
}

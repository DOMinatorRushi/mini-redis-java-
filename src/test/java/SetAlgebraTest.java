import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class SetAlgebraTest extends CommandTestBase {
    @BeforeEach
    void fill() {
        run("SADD", "a", "1", "2", "3");
        run("SADD", "b", "2", "3", "4");
    }

    @Test
    void intersection() {
        assertEquals(arr("2", "3"), run("SINTER", "a", "b"));
    }

    @Test
    void union() {
        assertEquals(arr("1", "2", "3", "4"), run("SUNION", "a", "b"));
    }

    @Test
    void difference() {
        assertEquals(arr("1"), run("SDIFF", "a", "b"));
        assertEquals(arr("4"), run("SDIFF", "b", "a"));
    }

    @Test
    void missingKeysCountAsEmptySets() {
        assertEquals(arr(), run("SINTER", "a", "nope"));
        assertEquals(arr("1", "2", "3"), run("SUNION", "a", "nope"));
        assertEquals(arr(), run("SDIFF", "nope", "a"));
    }

    @Test
    void oneKeyReturnsItself() {
        assertEquals(arr("1", "2", "3"), run("SINTER", "a"));
    }

    @Test
    void theStoredSetsAreNeverChanged() {
        run("SUNION", "a", "b");
        run("SINTER", "a", "b");
        run("SDIFF", "a", "b");
        assertEquals(arr("1", "2", "3"), run("SMEMBERS", "a"));
        assertEquals(arr("2", "3", "4"), run("SMEMBERS", "b"));
    }

    @Test
    void aWrongTypeAnywhereIsAnError() {
        run("SET", "s", "v");
        assertEquals(WRONGTYPE, run("SINTER", "a", "s"));
        assertEquals(WRONGTYPE, run("SUNION", "s", "a"));
    }

    @Test
    void wrongNumberOfArguments() {
        assertEquals("-ERR wrong number of arguments for 'sinter' command\r\n", run("SINTER"));
    }
}

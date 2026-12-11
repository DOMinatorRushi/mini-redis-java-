import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CommandHandlerTest {
    private String run(String... args) {
        return new String(CommandHandler.handle(List.of(args)), StandardCharsets.UTF_8);
    }

    @Test
    void pingReturnsPong() {
        assertEquals("+PONG\r\n", run("PING"));
    }

    @Test
    void pingWithMessageEchoesIt() {
        assertEquals("$2\r\nhi\r\n", run("PING", "hi"));
    }

    @Test
    void commandNamesAreCaseInsensitive() {
        assertEquals("+PONG\r\n", run("ping"));
    }

    @Test
    void echoReturnsTheArgument() {
        assertEquals("$5\r\nhello\r\n", run("ECHO", "hello"));
    }

    @Test
    void echoWithoutArgumentIsAnError() {
        assertTrue(run("ECHO").startsWith("-ERR wrong number"));
    }

    @Test
    void unknownCommandIsAnError() {
        assertEquals("-ERR unknown command 'FOO'\r\n", run("FOO"));
    }
}

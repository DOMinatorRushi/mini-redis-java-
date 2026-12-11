import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

public class RespDecoderTest {
    private RespDecoder.Result decode(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        return RespDecoder.decode(data, data.length);
    }

    @Test
    void decodesPing() {
        RespDecoder.Result r = decode("*1\r\n$4\r\nPING\r\n");
        assertEquals(List.of("PING"), r.command);
        assertEquals(14, r.consumed);
    }

    @Test
    void decodesSet() {
        RespDecoder.Result r = decode("*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$5\r\nrushi\r\n");
        assertEquals(List.of("SET", "name", "rushi"), r.command);
    }

    @Test
    void keepsSpacesInsideAnArgument() {
        RespDecoder.Result r = decode("*3\r\n$3\r\nSET\r\n$1\r\na\r\n$11\r\nhello world\r\n");
        assertEquals(List.of("SET", "a", "hello world"), r.command);
    }

    @Test
    void incompleteCommandReturnsNull() {
        assertNull(decode("*3\r\n$3\r\nSET\r\n$4\r\nna"));
    }

    @Test
    void emptyInputReturnsNull() {
        assertNull(decode(""));
    }

    @Test
    void onlyTheFirstCommandIsConsumed() {
        String two = "*1\r\n$4\r\nPING\r\n*2\r\n$4\r\nECHO\r\n$2\r\nhi\r\n";
        RespDecoder.Result r = decode(two);
        assertEquals(List.of("PING"), r.command);
        assertEquals(14, r.consumed);
    }

    @Test
    void badFirstByteThrows() {
        assertThrows(IllegalArgumentException.class, () -> decode("PING\r\n"));
    }
}

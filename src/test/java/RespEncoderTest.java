import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class RespEncoderTest {
    private String s(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }

    @Test
    void simpleString() {
        assertEquals("+PONG\r\n", s(RespEncoder.simpleString("PONG")));
    }

    @Test
    void error() {
        assertEquals("-ERR bad\r\n", s(RespEncoder.error("ERR bad")));
    }

    @Test
    void bulkString() {
        assertEquals("$5\r\nhello\r\n", s(RespEncoder.bulkString("hello")));
    }

    @Test
    void bulkStringCountsBytesNotCharacters() {
        // the euro sign is 3 bytes in UTF-8
        assertEquals("$3\r\n\u20ac\r\n", s(RespEncoder.bulkString("\u20ac")));
    }

    @Test
    void nullBulkString() {
        assertEquals("$-1\r\n", s(RespEncoder.bulkString(null)));
    }

    @Test
    void integer() {
        assertEquals(":42\r\n", s(RespEncoder.integer(42)));
    }
}

import org.junit.jupiter.api.BeforeEach;
import java.nio.charset.StandardCharsets;
import java.util.List;

public abstract class CommandTestBase {
    protected long now;

    @BeforeEach
    void setUpStore() {
        now = 1000;
        CommandHandler.store = new Store(() -> now);
    }

    protected String run(String... args) {
        return new String(CommandHandler.handle(List.of(args)), StandardCharsets.UTF_8);
    }

    // the expected RESP text for an array of strings (null means a null bulk string)
    protected String arr(String... items) {
        StringBuilder sb = new StringBuilder("*" + items.length + "\r\n");
        for (String s : items) {
            if (s == null) {
                sb.append("$-1\r\n");
            } else {
                sb.append("$").append(s.getBytes(StandardCharsets.UTF_8).length)
                  .append("\r\n").append(s).append("\r\n");
            }
        }
        return sb.toString();
    }

    protected static final String WRONGTYPE =
        "-WRONGTYPE Operation against a key holding the wrong kind of value\r\n";
}

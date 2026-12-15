import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class AllTypesTest extends CommandTestBase {
    private static final String[] KINDS = {"string", "list", "hash", "set"};

    // commands of each family, aimed at the key "k"
    private static final String[][][] COMMANDS = {
        {{"GET", "k"}, {"STRLEN", "k"}, {"INCR", "k"}, {"APPEND", "k", "x"}},
        {{"LLEN", "k"}, {"LPUSH", "k", "x"}, {"LRANGE", "k", "0", "-1"}, {"LPOP", "k"}},
        {{"HLEN", "k"}, {"HSET", "k", "f", "v"}, {"HGET", "k", "f"}, {"HGETALL", "k"}},
        {{"SCARD", "k"}, {"SADD", "k", "m"}, {"SMEMBERS", "k"}, {"SISMEMBER", "k", "m"}}
    };

    private void makeKey(int kind) {
        switch (kind) {
            case 0:
                run("SET", "k", "v");
                break;
            case 1:
                run("RPUSH", "k", "a");
                break;
            case 2:
                run("HSET", "k", "f", "v");
                break;
            default:
                run("SADD", "k", "m");
        }
    }

    @Test
    void everyCommandRejectsTheWrongType() {
        for (int kind = 0; kind < 4; kind++) {
            for (int other = 0; other < 4; other++) {
                if (other == kind) continue;
                for (String[] cmd : COMMANDS[other]) {
                    CommandHandler.store = new Store(() -> now);
                    makeKey(kind);
                    assertEquals(WRONGTYPE, run(cmd), "a " + KINDS[kind] + " key vs " + String.join(" ", cmd));
                }
            }
        }
    }

    @Test
    void typeNamesEveryKind() {
        for (int kind = 0; kind < 4; kind++) {
            CommandHandler.store = new Store(() -> now);
            makeKey(kind);
            assertEquals("+" + KINDS[kind] + "\r\n", run("TYPE", "k"));
        }
        assertEquals("+none\r\n", run("TYPE", "nope"));
    }

    @Test
    void expiryAndDeleteWorkOnEveryType() {
        for (int kind = 0; kind < 4; kind++) {
            CommandHandler.store = new Store(() -> now);
            makeKey(kind);
            assertEquals(":1\r\n", run("EXPIRE", "k", "10"));
            assertEquals(":10\r\n", run("TTL", "k"));
            assertEquals(":1\r\n", run("PERSIST", "k"));
            assertEquals(":1\r\n", run("DEL", "k"));
            assertEquals(":0\r\n", run("EXISTS", "k"));
        }
    }

    @Test
    void everyTypeExpires() {
        for (int kind = 0; kind < 4; kind++) {
            CommandHandler.store = new Store(() -> now);
            makeKey(kind);
            run("PEXPIRE", "k", "500");
            now += 500;
            assertEquals("+none\r\n", run("TYPE", "k"));
            now -= 500;
        }
    }

    @Test
    void emptyCollectionsDisappear() {
        run("RPUSH", "l", "a");
        run("LPOP", "l");
        run("HSET", "h", "f", "v");
        run("HDEL", "h", "f");
        run("SADD", "s", "m");
        run("SREM", "s", "m");
        assertEquals(":0\r\n", run("DBSIZE"));
    }

    @Test
    void setReplacesAnyType() {
        for (int kind = 1; kind < 4; kind++) {
            CommandHandler.store = new Store(() -> now);
            makeKey(kind);
            assertEquals("+OK\r\n", run("SET", "k", "x"));
            assertEquals("+string\r\n", run("TYPE", "k"));
        }
    }

    @Test
    void aDeletedKeyCanChangeType() {
        run("RPUSH", "k", "a");
        run("DEL", "k");
        run("HSET", "k", "f", "v");
        assertEquals("+hash\r\n", run("TYPE", "k"));
    }

    @Test
    void dbsizeCountsEveryType() {
        run("SET", "s", "v");
        run("RPUSH", "l", "a");
        run("HSET", "h", "f", "v");
        run("SADD", "st", "m");
        assertEquals(":4\r\n", run("DBSIZE"));
    }
}

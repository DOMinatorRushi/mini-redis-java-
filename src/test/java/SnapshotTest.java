import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

public class SnapshotTest extends CommandTestBase {
    @TempDir
    Path dir;

    @AfterEach
    void resetSnapshotState() {
        Snapshot.file = Path.of("dump.mrdb");
        Snapshot.dirty = false;
    }

    private Store filledStore() {
        Store s = new Store(() -> now);
        s.set("s", "hello \u20ac\nworld", -1);
        s.push("l", List.of("x", "y", "z"), false);
        s.hashOf("h", true).put("f", "v");
        s.hashOf("h", true).put("g", "w");
        s.setOf("st", true).add("m1");
        s.setOf("st", true).add("m2");
        s.set("t", "temp", now + 5000);
        return s;
    }

    @Test
    void saveAndLoadKeepsEveryType() throws IOException {
        Path file = dir.resolve("dump.mrdb");
        assertEquals(5, Snapshot.save(filledStore(), file));

        Store b = new Store(() -> now);
        assertEquals(5, Snapshot.load(b, file));
        assertEquals("hello \u20ac\nworld", b.get("s"));
        assertEquals(List.of("x", "y", "z"), b.range("l", 0, -1));
        assertEquals(2, b.hashOf("h", false).size());
        assertEquals("w", b.hashOf("h", false).get("g"));
        assertEquals(Set.of("m1", "m2"), b.setOf("st", false));
        assertEquals("list", b.type("l"));
        assertEquals("hash", b.type("h"));
        assertEquals("set", b.type("st"));
    }

    @Test
    void expiryTimesSurvive() throws IOException {
        Path file = dir.resolve("dump.mrdb");
        Snapshot.save(filledStore(), file);
        Store b = new Store(() -> now);
        Snapshot.load(b, file);
        assertEquals(5000, b.ttlMillis("t"));
        assertEquals(-1, b.ttlMillis("s"));
    }

    @Test
    void keysThatExpiredWhileTheServerWasOffAreSkipped() throws IOException {
        Path file = dir.resolve("dump.mrdb");
        Snapshot.save(filledStore(), file);
        now += 6000;
        Store b = new Store(() -> now);
        assertEquals(4, Snapshot.load(b, file));
        assertFalse(b.exists("t"));
    }

    @Test
    void aMissingFileMeansNothingToLoad() throws IOException {
        assertEquals(-1, Snapshot.load(new Store(), dir.resolve("nope.mrdb")));
    }

    @Test
    void aBrokenFileIsRejected() throws IOException {
        Path file = dir.resolve("bad.mrdb");
        Files.writeString(file, "this is not a snapshot at all");
        assertThrows(IOException.class, () -> Snapshot.load(new Store(), file));
    }

    @Test
    void aSecondSaveReplacesTheFirst() throws IOException {
        Path file = dir.resolve("dump.mrdb");
        Snapshot.save(filledStore(), file);
        Store small = new Store(() -> now);
        small.set("only", "one", -1);
        assertEquals(1, Snapshot.save(small, file));
        Store b = new Store(() -> now);
        assertEquals(1, Snapshot.load(b, file));
        assertFalse(Files.exists(Path.of(file.toString() + ".tmp")));
    }

    @Test
    void theSaveCommandWritesTheFile() {
        Snapshot.file = dir.resolve("cmd.mrdb");
        run("SET", "a", "1");
        Snapshot.dirty = true;
        assertEquals("+OK\r\n", run("SAVE"));
        assertTrue(Files.exists(Snapshot.file));
        assertFalse(Snapshot.dirty);
    }
}

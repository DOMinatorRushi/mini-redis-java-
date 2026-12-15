import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.Path;
import java.util.*;

public class Server {
    static class ClientState {
        byte[] buf = new byte[0];
    }

    static volatile boolean stopping = false;

    // commands that never change data, so they do not make the snapshot "dirty"
    private static final Set<String> READ_ONLY = Set.of(
        "PING", "ECHO", "GET", "EXISTS", "TTL", "PTTL", "TYPE", "DBSIZE", "STRLEN",
        "LRANGE", "LLEN", "LINDEX", "HGET", "HMGET", "HEXISTS", "HLEN", "HGETALL", "HKEYS", "HVALS",
        "SISMEMBER", "SMEMBERS", "SCARD", "SINTER", "SUNION", "SDIFF", "KEYS", "SAVE");

    // usage: Server [port] [snapshot file]
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 6379;
        if (args.length > 1) Snapshot.file = Path.of(args[1]);

        // Day 18: bring back the saved data. A broken file stops the server on purpose,
        // so the next autosave cannot overwrite it.
        int loaded = Snapshot.load(CommandHandler.store, Snapshot.file);
        if (loaded >= 0) System.out.println("Loaded " + loaded + " key(s) from " + Snapshot.file);

        // On Ctrl + C, ask the main loop to stop and wait for it to save
        Thread mainThread = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            stopping = true;
            try {
                mainThread.join(3000);
            } catch (InterruptedException ignored) {
            }
        }));

        Selector selector = Selector.open();
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        serverChannel.bind(new InetSocketAddress(port));
        serverChannel.configureBlocking(false);
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);
        System.out.println("Listening on port " + port + " (NIO)...");

        ByteBuffer readBuf = ByteBuffer.allocate(4096);
        long lastSweep = System.currentTimeMillis();
        long lastSave = lastSweep;

        while (!stopping) {
            selector.select(100); // wake up at least every 100 ms
            Iterator<SelectionKey> it = selector.selectedKeys().iterator();
            while (it.hasNext()) {
                SelectionKey key = it.next();
                it.remove();
                try {
                    if (key.isAcceptable()) {
                        accept(serverChannel, selector);
                    } else if (key.isReadable()) {
                        read(key, readBuf);
                    }
                } catch (IOException | RuntimeException e) {
                    System.out.println("Client error: " + e.getMessage());
                    close(key);
                }
            }

            long now = System.currentTimeMillis();
            if (now - lastSweep >= 100) { // active expiry
                int removed = CommandHandler.store.sweep();
                if (removed > 0) {
                    System.out.println("Expired " + removed + " key(s)");
                    Snapshot.dirty = true;
                }
                lastSweep = now;
            }
            if (Snapshot.dirty && now - lastSave >= 60_000) { // autosave
                trySave("Autosaved");
                lastSave = now;
            }
        }

        if (Snapshot.dirty) trySave("Saved on shutdown:");
        System.out.println("Bye");
    }

    private static void trySave(String label) {
        try {
            int n = Snapshot.save(CommandHandler.store, Snapshot.file);
            System.out.println(label + " " + n + " key(s)");
        } catch (IOException e) {
            System.out.println("Save failed: " + e.getMessage());
        }
    }

    private static void markDirty(List<String> cmd) {
        if (!cmd.isEmpty() && !READ_ONLY.contains(cmd.get(0).toUpperCase())) {
            Snapshot.dirty = true;
        }
    }

    private static void accept(ServerSocketChannel serverChannel, Selector selector) throws IOException {
        SocketChannel client = serverChannel.accept();
        if (client == null) return;
        client.configureBlocking(false);
        client.register(selector, SelectionKey.OP_READ, new ClientState());
        System.out.println("Client connected: " + client.getRemoteAddress());
    }

    private static void read(SelectionKey key, ByteBuffer readBuf) throws IOException {
        SocketChannel ch = (SocketChannel) key.channel();
        ClientState state = (ClientState) key.attachment();

        readBuf.clear();
        int n = ch.read(readBuf);
        if (n == -1) {
            System.out.println("Client disconnected");
            close(key);
            return;
        }

        readBuf.flip();
        byte[] chunk = new byte[readBuf.remaining()];
        readBuf.get(chunk);
        byte[] merged = new byte[state.buf.length + chunk.length];
        System.arraycopy(state.buf, 0, merged, 0, state.buf.length);
        System.arraycopy(chunk, 0, merged, state.buf.length, chunk.length);
        state.buf = merged;

        while (true) {
            RespDecoder.Result r = RespDecoder.decode(state.buf, state.buf.length);
            if (r == null) break;

            System.out.println("Command: " + r.command);
            markDirty(r.command);
            ByteBuffer out = ByteBuffer.wrap(CommandHandler.handle(r.command));
            while (out.hasRemaining()) ch.write(out);

            state.buf = Arrays.copyOfRange(state.buf, r.consumed, state.buf.length);
        }
    }

    private static void close(SelectionKey key) {
        key.cancel();
        try {
            key.channel().close();
        } catch (IOException ignored) {
        }
    }
}

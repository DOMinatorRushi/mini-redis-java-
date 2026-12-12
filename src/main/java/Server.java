import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.*;

public class Server {
    static class ClientState {
        byte[] buf = new byte[0];
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 6379;

        Selector selector = Selector.open();
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        serverChannel.bind(new InetSocketAddress(port));
        serverChannel.configureBlocking(false);
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);
        System.out.println("Listening on port " + port + " (NIO)...");

        ByteBuffer readBuf = ByteBuffer.allocate(4096);
        long lastSweep = System.currentTimeMillis();

        while (true) {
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

            // Day 10: active expiry, every 100 ms
            long now = System.currentTimeMillis();
            if (now - lastSweep >= 100) {
                int removed = CommandHandler.store.sweep();
                if (removed > 0) System.out.println("Expired " + removed + " key(s)");
                lastSweep = now;
            }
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

package de.mini4k.bruecke;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** One read-only loopback viewer. Never writes to USB or waits for a viewer on the reader thread. */
final class ObservationBridge implements Closeable {
    static final int PORT = 18091;
    private final ServerSocket listener = new ServerSocket();
    private final ArrayBlockingQueue<Sample> queue = new ArrayBlockingQueue<>(30);
    private final String token;
    private volatile Socket client;
    private volatile boolean connected;
    private long sequence;
    private volatile long dropped;

    private static final class Sample {
        final long id;
        final BildTeiler.Bild frame;
        final Observation observation;

        Sample(long id, BildTeiler.Bild frame, Observation observation) {
            this.id = id;
            this.frame = frame;
            this.observation = observation;
        }
    }

    ObservationBridge(int port) throws IOException {
        byte[] random = new byte[16];
        new SecureRandom().nextBytes(random);
        StringBuilder key = new StringBuilder();
        for (byte b : random) key.append(Integer.toHexString(256 + (b & 255)).substring(1));
        token = key.toString();
        try {
            listener.bind(new InetSocketAddress("127.0.0.1", port), 1);
        } catch (IOException failure) {
            close();
            throw failure;
        }
        new Thread(this::serve, "icarus-observer").start();
    }

    int port() { return listener.getLocalPort(); }
    String token() { return token; }
    boolean connected() { return connected; }
    long dropped() { return dropped; }

    // Single USB producer. BildTeiler allocates a new payload for each frame.
    void offer(BildTeiler.Bild frame, Observation observation) {
        if (connected && !queue.offer(new Sample(++sequence, frame, observation))) dropped++;
    }

    private void serve() {
        try {
            while (!listener.isClosed()) {
                try (Socket socket = listener.accept()) {
                    client = socket;
                    if (listener.isClosed()) break;
                    socket.setSoTimeout(5000);
                    byte[] supplied = new byte[32];
                    new DataInputStream(socket.getInputStream()).readFully(supplied);
                    if (!MessageDigest.isEqual(supplied, token.getBytes(StandardCharsets.US_ASCII))) continue;
                    queue.clear();
                    connected = true;
                    stream(new DataOutputStream(socket.getOutputStream()));
                } catch (IOException disconnected) {
                    // Re-accept a viewer after EOF, invalid handshake or transport loss.
                    if (client == null) break;
                } finally {
                    connected = false;
                    client = null;
                    queue.clear();
                }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            close();
        }
    }

    private void stream(DataOutputStream out) throws IOException, InterruptedException {
        out.writeBytes("ICARUS1\n");
        long last = -1;
        boolean h264 = false;
        while (!listener.isClosed()) {
            Sample s = queue.poll(1, TimeUnit.SECONDS);
            if (s == null) {
                out.writeInt(0); // heartbeat
                continue;
            }
            BildTeiler.Bild b = s.frame;
            boolean restart = (b.schluessel && b.vorspann == null) || last < 0 || s.id != last + 1 || h264 != b.h264;
            if (restart && !b.schluessel) continue;
            h264 = b.h264;
            last = s.id;
            int prefix = restart && b.vorspann != null ? b.vorspann.length : 0;
            String header = "{\"id\":" + s.id + ",\"codec\":\"" + (h264 ? "h264" : "hevc")
                    + "\",\"restart\":" + restart + ",\"prefix_bytes\":" + prefix
                    + ",\"dropped\":" + dropped + ",\"observation\":" + s.observation.json() + "}";
            byte[] json = header.getBytes(StandardCharsets.UTF_8);
            out.writeInt(json.length);
            out.writeInt(prefix + b.daten.length);
            out.write(json);
            if (prefix != 0) out.write(b.vorspann);
            out.write(b.daten);
        }
    }

    private static void quietClose(Closeable c) {
        if (c != null) try { c.close(); } catch (IOException ignored) { }
    }

    @Override public void close() {
        connected = false;
        quietClose(listener);
        quietClose(client);
        queue.clear();
    }
}
